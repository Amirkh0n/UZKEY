package uz.ozkey.keyboard.service

import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.json.Json
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.SettingsRepository
import uz.ozkey.keyboard.engine.DefaultKeyboardEngine
import uz.ozkey.keyboard.engine.TypingConfig

@AndroidEntryPoint
class OzkeyImeService : InputMethodService() {

    @Inject lateinit var repository: SettingsRepository

    private val scope = MainScope()
    private val engine = DefaultKeyboardEngine(SystemClock::uptimeMillis)
    private var view: KeyboardView? = null
    private var settings = KeyboardSettings()

    private val layouts: Map<LayerId, KeyboardLayout> by lazy {
        listOf("letters", "numbers", "symbols", "developer")
            .map { name -> assets.open("layouts/$name.json").bufferedReader().use { it.readText() } }
            .map { Json.decodeFromString<KeyboardLayout>(it) }
            .associateBy { it.layer }
    }

    override fun onCreate() {
        super.onCreate()
        repository.settings.onEach { settings = it; applySettings() }.launchIn(scope)
        engine.state.onEach { view?.state = it }.launchIn(scope)
    }

    override fun onCreateInputView(): View =
        KeyboardView(this, layouts, engine::dispatch, ::feedback).also {
            view = it
            it.state = engine.state.value
            applySettings()
        }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        engine.onStartInput(
            policyFor(info.inputType, info.imeOptions),
            InputConnectionEditor({ currentInputConnection }, info),
            initialLayer(info.inputType),
        )
        view?.state = engine.state.value
    }

    override fun onFinishInputView(finishingInput: Boolean) {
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
        engine.config = TypingConfig(settings.tabMode, settings.indentSize)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        view?.rowsHeightDp = if (landscape) settings.heightLandscapeDp else settings.heightPortraitDp
        view?.developerRow = settings.developerMode
    }

    private fun feedback(source: View) {
        if (settings.vibration) source.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (settings.sound) getSystemService(AudioManager::class.java).playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
    }
}
