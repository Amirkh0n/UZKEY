package uz.ozkey.keyboard.service

import android.content.ClipboardManager
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import uz.ozkey.core.model.ClipItem
import uz.ozkey.core.model.ClipboardRepository
import uz.ozkey.core.model.CodeSnippet
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.Panel
import uz.ozkey.core.model.Profile
import uz.ozkey.core.model.ProfileRepository
import uz.ozkey.core.model.SnippetRepository
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.KeyboardTheme
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.LayoutRepository
import uz.ozkey.core.model.SettingsRepository
import uz.ozkey.core.model.ThemeRepository
import uz.ozkey.keyboard.engine.DefaultKeyboardEngine
import uz.ozkey.keyboard.engine.TypingConfig

@AndroidEntryPoint
class OzkeyImeService : InputMethodService() {

    @Inject lateinit var repository: SettingsRepository
    @Inject lateinit var layoutRepository: LayoutRepository
    @Inject lateinit var themeRepository: ThemeRepository
    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var snippetRepository: SnippetRepository
    @Inject lateinit var clipboardRepository: ClipboardRepository

    private val scope = MainScope()
    private val engine = DefaultKeyboardEngine(SystemClock::uptimeMillis)
    private var view: KeyboardView? = null
    private var root: FrameLayout? = null
    private var profiles = emptyList<Profile>()
    private var snippets = emptyList<CodeSnippet>()
    private var clips = emptyList<ClipItem>()
    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener { captureClipboard() }
    private var settings = KeyboardSettings()
    private var customTheme: KeyboardTheme? = null
    private var layouts: Map<LayerId, KeyboardLayout>? = null

    override fun onCreate() {
        super.onCreate()
        repository.settings.onEach { settings = it; applySettings() }.launchIn(scope)
        layoutRepository.layouts.onEach { layouts = it; view?.layouts = it }.launchIn(scope)
        themeRepository.custom.onEach { customTheme = it; applySettings() }.launchIn(scope)
        profileRepository.profiles.onEach { profiles = it; applySettings() }.launchIn(scope)
        snippetRepository.search("").onEach { snippets = it; applySettings() }.launchIn(scope)
        clipboardRepository.items.onEach { clips = it }.launchIn(scope)
        engine.state.onEach { view?.state = it }.launchIn(scope)
    }

    override fun onCreateInputView(): View =
        FrameLayout(this).also { frame ->
        root = frame
        KeyboardView(this, layouts ?: layoutRepository.builtin, ::onKey, ::feedback).also {
            view = it
            it.state = engine.state.value
            applySettings()
            frame.addView(it)
        }
    }

    private fun onKey(action: KeyAction) {
        if (action is KeyAction.OpenPanel) showPanel(action.panel) else engine.dispatch(action)
    }

    private fun profile() = profiles.firstOrNull { it.id == settings.activeProfileId }

    private fun showPanel(panel: Panel) {
        val frame = root ?: return
        val keyboard = view ?: return
        val policy = engine.state.value.policy
        val entries = when (panel) {
            Panel.SNIPPETS -> snippets
                .filter { s -> profile()?.language.let { it.isNullOrEmpty() || s.language == it } }
                .map { s -> PanelEntry(s.title, { engine.insert(s.content) }) }
            Panel.CLIPBOARD -> if (!policy.clipboardHistoryAllowed || !settings.clipboardHistory) {
                emptyList()
            } else {
                clips.map { c ->
                    PanelEntry(
                        (if (c.favorite) "★ " else "") + c.content.take(80),
                        { engine.insert(c.content) },
                        { scope.launch { clipboardRepository.setFavorite(c.id, !c.favorite) } },
                    )
                }
            }
            Panel.PROFILES -> (listOf<Profile?>(null) + profiles).map { p ->
                PanelEntry(p?.name ?: getString(R.string.everyday), {
                    scope.launch { repository.update { it.copy(activeProfileId = p?.id) } }
                })
            }
        }
        val clear = if (panel == Panel.CLIPBOARD) {
            PanelEntry(getString(R.string.clear), { scope.launch { clipboardRepository.clear() } })
        } else {
            null
        }
        closePanel()
        val style = KeyboardStyle.from(settings, customTheme, resources.configuration)
        frame.addView(panelView(this, entries, clear, style.theme, ::closePanel), frame.width, keyboard.height)
        keyboard.visibility = View.INVISIBLE
    }

    private fun closePanel() {
        val frame = root ?: return
        while (frame.childCount > 1) frame.removeViewAt(1)
        view?.visibility = View.VISIBLE
    }

    /** Called only while the keyboard is on screen, as Android and the privacy rules require. */
    private fun captureClipboard() {
        if (!settings.clipboardHistory || !engine.state.value.policy.clipboardHistoryAllowed) return
        val clip = getSystemService(ClipboardManager::class.java).primaryClip ?: return
        val sensitive = clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true
        if (sensitive || clip.itemCount == 0) return
        val text = clip.getItemAt(0).text?.toString() ?: return
        scope.launch { clipboardRepository.add(text) }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        engine.onStartInput(
            policyFor(info.inputType, info.imeOptions),
            InputConnectionEditor({ currentInputConnection }, info),
            initialLayer(info.inputType),
        )
        view?.state = engine.state.value
        closePanel()
        applySettings()
        getSystemService(ClipboardManager::class.java).addPrimaryClipChangedListener(clipboardListener)
        captureClipboard()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        getSystemService(ClipboardManager::class.java).removePrimaryClipChangedListener(clipboardListener)
        closePanel()
        view?.cancelTouches()
        engine.onFinishInput()
        super.onFinishInputView(finishingInput)
    }

    // The full-screen editor would hide the app being typed into.
    override fun onEvaluateFullscreenMode() = false

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun applySettings() {
        val profile = profile()
        val plain = engine.state.value.policy.rawTerminal || !engine.state.value.policy.developerModeAllowed
        engine.config = TypingConfig(
            tabMode = settings.tabMode,
            indentSize = settings.indentSize,
            autoPairing = profile?.autoPairing == true && !plain,
            pairAngleBrackets = profile?.language == "html",
            triggers = snippets.filter { profile == null || it.language == profile.language }
                .mapNotNull { s -> s.trigger?.let { it to s.content } }.toMap(),
        )
        view?.profileRow = if (settings.developerMode) profileKeys(profile) else null
        view?.style = KeyboardStyle.from(settings, customTheme, resources.configuration)
    }

    private fun feedback(source: View) {
        if (settings.vibration) source.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (settings.sound) getSystemService(AudioManager::class.java).playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
    }
}
