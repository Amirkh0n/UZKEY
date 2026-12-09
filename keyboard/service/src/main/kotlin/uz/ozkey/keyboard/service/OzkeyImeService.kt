package uz.ozkey.keyboard.service

import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.view.inputmethod.InputMethodManager
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import uz.ozkey.core.model.AppRuleRepository
import uz.ozkey.core.model.ClipItem
import uz.ozkey.core.model.OneHandMode
import uz.ozkey.core.model.selectProfile
import uz.ozkey.core.model.ClipboardRepository
import uz.ozkey.core.model.CodeSnippet
import uz.ozkey.core.model.DictionaryRepository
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
import uz.ozkey.keyboard.engine.Suggester
import uz.ozkey.keyboard.engine.SwipeRecognizer
import uz.ozkey.keyboard.engine.TypingConfig

@AndroidEntryPoint
class OzkeyImeService : InputMethodService() {

    @Inject lateinit var repository: SettingsRepository
    @Inject lateinit var layoutRepository: LayoutRepository
    @Inject lateinit var themeRepository: ThemeRepository
    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var snippetRepository: SnippetRepository
    @Inject lateinit var clipboardRepository: ClipboardRepository
    @Inject lateinit var dictionary: DictionaryRepository
    @Inject lateinit var appRules: AppRuleRepository

    private val scope = MainScope()
    private val engine = DefaultKeyboardEngine(SystemClock::uptimeMillis)
    private var view: KeyboardView? = null
    private var suggester: Suggester? = null
    private var rules = emptyMap<String, Long>()
    private var override: Pair<String?, Long?>? = null
    private var appPackage: String? = null
    private var suggesterLanguage: String? = null
    private var suggesterJob: Job? = null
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
        repository.settings.onEach { settings = it; loadSuggester(); view?.layouts = shownLayouts(); applySettings() }.launchIn(scope)
        layoutRepository.layouts.onEach { layouts = it; view?.layouts = shownLayouts() }.launchIn(scope)
        themeRepository.custom.onEach { customTheme = it; applySettings() }.launchIn(scope)
        profileRepository.profiles.onEach { profiles = it; applySettings() }.launchIn(scope)
        snippetRepository.search("").onEach { snippets = it; applySettings() }.launchIn(scope)
        clipboardRepository.items.onEach { clips = it }.launchIn(scope)
        appRules.rules.onEach { rules = it; applySettings() }.launchIn(scope)
        engine.state.onEach { view?.state = it }.launchIn(scope)
    }

    override fun onCreateInputView(): View =
        FrameLayout(this).also { frame ->
        root = frame
        KeyboardView(this, shownLayouts(), ::onKey, ::feedback).also {
            view = it
            it.state = engine.state.value
            applySettings()
            frame.addView(it)
        }
    }

    private fun onKey(action: KeyAction) {
        when (action) {
            is KeyAction.OpenPanel -> when (action.panel) {
                Panel.DEV_ROW -> scope.launch { repository.update { it.copy(developerMode = !it.developerMode) } }
                Panel.SETTINGS -> startActivity(
                    Intent().setClassName(packageName, "uz.ozkey.app.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                Panel.VOICE -> switchToVoice()
                else -> showPanel(action.panel)
            }
            KeyAction.NextLanguage -> {
                val all = DictionaryRepository.LANGUAGES
                val next = all[(all.indexOf(settings.activeLanguage) + 1) % all.size]
                scope.launch { repository.update { it.copy(activeLanguage = next) } }
            }
            else -> engine.dispatch(action)
        }
    }

    private fun shownLayouts(): Map<LayerId, KeyboardLayout> {
        val base = layouts ?: layoutRepository.builtin
        return when (settings.activeLanguage) {
            "ru" -> base + (LayerId.LETTERS to layoutRepository.russian)
            "en" -> base + (LayerId.LETTERS to layoutRepository.english)
            else -> base
        }
    }

    private fun loadSuggester() {
        val language = settings.activeLanguage
        if (language == suggesterLanguage) return
        suggesterLanguage = language
        suggester = null
        suggesterJob?.cancel()
        suggesterJob = scope.launch {
            val words = dictionary.words(language)
            dictionary.personal(language).collectLatest { own ->
                // The Uzbek list is too small to judge what is a typo.
                suggester = withContext(Dispatchers.Default) {
                    Suggester(words, own.associate { it.word to it.frequency }, language != "uz")
                }
                applySettings()
            }
        }
    }

    private fun profile(): Profile? {
        val id = selectProfile(appPackage, rules, settings.appProfiles, override, settings.activeProfileId)
        return profiles.firstOrNull { it.id == id }
    }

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
                // Tap switches now; long press also makes it the rule for this app.
                PanelEntry(p?.name ?: getString(R.string.everyday), {
                    override = appPackage to p?.id
                    scope.launch { repository.update { it.copy(activeProfileId = p?.id) } }
                    applySettings()
                }, {
                    override = null
                    appPackage?.let { name -> scope.launch { appRules.set(name, p?.id) } }
                })
            } + listOf(
                oneHand(R.string.one_hand_left, OneHandMode.LEFT, 80),
                oneHand(R.string.one_hand_right, OneHandMode.RIGHT, 80),
                oneHand(R.string.one_hand_off, OneHandMode.OFF, 100),
            )
            Panel.EDIT -> listOf(
                R.string.select_all to android.R.id.selectAll,
                R.string.copy to android.R.id.copy,
                R.string.cut to android.R.id.cut,
                R.string.paste to android.R.id.paste,
            ).map { (title, id) ->
                PanelEntry(getString(title), { currentInputConnection?.performContextMenuAction(id); closePanel() })
            }
            Panel.EMOJI, Panel.DEV_ROW, Panel.VOICE, Panel.SETTINGS -> emptyList()
        }
        val clear = if (panel == Panel.CLIPBOARD) {
            PanelEntry(getString(R.string.clear), { scope.launch { clipboardRepository.clear() } })
        } else {
            null
        }
        closePanel()
        val style = KeyboardStyle.from(settings, customTheme, resources.configuration)
        val content = if (panel == Panel.EMOJI) {
            emojiView(this, style.theme, engine::insert, ::closePanel)
        } else {
            panelView(this, entries, clear, style.theme, ::closePanel)
        }
        // The emoji grid needs more room than a short keyboard offers.
        val height = if (panel == Panel.EMOJI) maxOf(keyboard.height, (300 * resources.displayMetrics.density).toInt()) else keyboard.height
        frame.addView(content, frame.width, height)
        keyboard.visibility = View.INVISIBLE
    }

    /** The enabled input method that offers a voice subtype, if any. */
    private fun voiceIme() = getSystemService(InputMethodManager::class.java)?.enabledInputMethodList
        ?.firstOrNull { ime ->
            ime.packageName != packageName &&
                (0 until ime.subtypeCount).any { ime.getSubtypeAt(it).mode.equals("voice", ignoreCase = true) }
        }

    private fun switchToVoice() {
        val id = voiceIme()?.id ?: return
        if (Build.VERSION.SDK_INT >= 28) {
            switchInputMethod(id)
        } else {
            @Suppress("DEPRECATION")
            getSystemService(InputMethodManager::class.java)?.setInputMethod(window.window?.attributes?.token, id)
        }
    }

    private fun oneHand(title: Int, mode: OneHandMode, width: Int) = PanelEntry(getString(title), {
        scope.launch { repository.update { it.copy(oneHandMode = mode, widthPercent = width) } }
    })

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
        if (info.packageName != appPackage) override = null
        appPackage = info.packageName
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
            suggester = suggester?.takeIf { profile == null && !plain },
            autocorrect = settings.autocorrect,
            autoCapitalize = settings.autoCapitalize,
            onWord = { word -> scope.launch { dictionary.learn(word, settings.activeLanguage) } },
            triggers = snippets.filter { profile == null || it.language == profile.language }
                .mapNotNull { s -> s.trigger?.let { it to s.content } }.toMap(),
        )
        view?.onSwipe = if (settings.swipeTyping && engine.config.suggester != null &&
            engine.state.value.policy.suggestionsAllowed
        ) {
            { trace, keys, width ->
                val words = engine.config.suggester?.ranked.orEmpty()
                engine.swipe(SwipeRecognizer.recognize(trace, keys, width, words))
            }
        } else {
            null
        }
        view?.profileRow = profileKeys(profile, voice = voiceIme() != null)
        view?.spaceLabel = settings.activeLanguage.uppercase()
        view?.style = KeyboardStyle.from(settings, customTheme, resources.configuration)
    }

    private fun feedback(source: View) {
        if (settings.vibration) source.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (settings.sound) getSystemService(AudioManager::class.java).playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
    }
}
