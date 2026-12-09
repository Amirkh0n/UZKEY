package uz.ozkey.keyboard.engine

import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.ModifierState
import uz.ozkey.core.model.SpecialKey
import uz.ozkey.core.model.TabMode

class DefaultKeyboardEngine(private val clock: () -> Long) : KeyboardEngine {

    private val mutableState = MutableStateFlow(KeyboardState())
    override val state = mutableState.asStateFlow()
    override var config = TypingConfig()

    private var editor: EditorPort? = null
    private var lastTap: Pair<ModifierKey, Long>? = null
    /** Original and replacement of the correction that Backspace can still undo. */
    private var undo: Pair<String, String>? = null
    private var lastSwipe: String? = null
    private var autoShift = false

    override fun onStartInput(policy: InputPolicy, editor: EditorPort, layer: LayerId) {
        this.editor = editor
        lastTap = null
        undo = null
        lastSwipe = null
        autoShift = false
        mutableState.value = KeyboardState(layer = layer, policy = policy)
        applyAutoShift(editor)
    }

    override fun onFinishInput() {
        editor = null
        mutableState.value = KeyboardState()
    }

    override fun dispatch(action: KeyAction) {
        if (action is KeyAction.ToggleModifier) return toggle(action.modifier)
        lastTap = null
        if (action is KeyAction.LockModifier) {
            setModifier(action.modifier, ModifierState.LOCKED)
            return
        }
        if (action is KeyAction.SwitchLayer) {
            mutableState.update { it.copy(layer = action.layer) }
            return
        }
        val target = editor ?: return
        val current = state.value
        val reverting = undo
        undo = null
        val swiped = lastSwipe
        lastSwipe = null
        if (action is KeyAction.AcceptSuggestion) {
            // After a swipe the typed word and its space are replaced.
            if (swiped != null && target.textBeforeCursor(swiped.length) == swiped) {
                target.deleteAround(swiped.length, 0)
            }
            val word = wordBefore(target)
            if (word.isNotEmpty()) target.deleteAround(word.length, 0)
            target.commitText(action.word + " ")
            learn(action.word)
            refresh(target)
            return
        }
        // FN only remaps keys inside the keyboard; it is never sent to the app.
        val fn = current.isActive(ModifierKey.FN)
        val modifiers = current.modifiers.keys - ModifierKey.FN
        val chord = modifiers.any { it == ModifierKey.CTRL || it == ModifierKey.ALT }
        when (action) {
            is KeyAction.CommitText -> if (chord) {
                // Only Latin letters and digits have Android key codes.
                action.text.singleOrNull()
                    ?.takeIf { it in 'a'..'z' || it in '0'..'9' }
                    ?.let { target.sendShortcut(it, modifiers) }
                    ?: if (action.text == " ") target.sendShortcut(' ', modifiers) else Unit
            } else {
                val shift = current.isActive(ModifierKey.SHIFT)
                val text = if (shift) action.text.uppercase(Locale.ROOT) else action.text
                if (text.length == 1 && text[0] in SEPARATORS) finishWord(target, text)
                if (!config.autoPairing || !AutoPair.type(target, text, config.pairAngleBrackets)) {
                    target.commitText(text)
                }
            }
            is KeyAction.SendKey -> sendKey(target, fnKey(action.key)?.takeIf { fn } ?: action.key, modifiers)
            KeyAction.Backspace -> if (fn) {
                target.sendKey(SpecialKey.FORWARD_DELETE, modifiers)
            } else if (chord) {
                target.sendKey(SpecialKey.BACKSPACE, modifiers)
            } else if (reverting != null && target.textBeforeCursor(reverting.second.length) == reverting.second) {
                target.deleteAround(reverting.second.length, 0)
                target.commitText(reverting.first)
            } else if (!config.autoPairing || !AutoPair.backspace(target, config.pairAngleBrackets)) {
                target.deleteBeforeCursor()
            }
            KeyAction.Enter -> {
                finishWord(target, "")
                target.performEnter()
            }
            is KeyAction.ToggleModifier, is KeyAction.LockModifier, is KeyAction.SwitchLayer,
            is KeyAction.OpenPanel, KeyAction.NextLanguage, is KeyAction.AcceptSuggestion -> Unit
        }
        releaseLatched()
        refresh(target)
    }

    private fun wordBefore(target: EditorPort) =
        target.textBeforeCursor(48).takeLastWhile { it.isLetter() || it in WORD_MARKS }

    private fun refresh(target: EditorPort) {
        val suggester = config.suggester?.takeIf { state.value.policy.suggestionsAllowed }
        val words = suggester?.suggest(wordBefore(target)).orEmpty()
        mutableState.update { it.copy(suggestions = words) }
        applyAutoShift(target)
    }

    private fun applyAutoShift(target: EditorPort) {
        val current = state.value.stateOf(ModifierKey.SHIFT)
        val want = config.autoCapitalize && state.value.policy.capSentences && startsSentence(target.textBeforeCursor(8))
        if (want && current == ModifierState.INACTIVE) {
            setModifier(ModifierKey.SHIFT, ModifierState.LATCHED)
            autoShift = true
        } else if (!want && autoShift && current == ModifierState.LATCHED) {
            setModifier(ModifierKey.SHIFT, ModifierState.INACTIVE)
        }
        if (!want) autoShift = false
    }

    private fun startsSentence(before: String): Boolean {
        if (before.isEmpty() || before.endsWith("\n")) return true
        val trimmed = before.trimEnd(' ')
        return trimmed.length < before.length && trimmed.isNotEmpty() && trimmed.last() in ".!?…"
    }

    /** Runs before [separator] is typed: autocorrects and learns the word that just ended. */
    private fun finishWord(target: EditorPort, separator: String) {
        val suggester = config.suggester?.takeIf { state.value.policy.suggestionsAllowed } ?: return
        val word = wordBefore(target)
        if (word.isEmpty()) return
        val fixed = if (config.autocorrect && separator.isNotEmpty()) suggester.correction(word) else null
        if (fixed != null) {
            target.deleteAround(word.length, 0)
            target.commitText(fixed)
            // Backspace after the separator restores what was typed.
            undo = (word + separator) to (fixed + separator)
        } else {
            learn(word)
        }
    }

    private fun learn(word: String) {
        if (state.value.policy.learningAllowed && word.length in 2..30) {
            config.suggester?.record(word)
            config.onWord(word)
        }
    }

    override fun insert(text: String) {
        val target = editor ?: return
        // A terminal runs every line it receives, so pasting several lines would execute them.
        if (state.value.policy.rawTerminal && text.any { it == '\n' || it == '\r' }) return
        target.commitText(text)
    }

    override fun swipe(candidates: List<String>) {
        val target = editor ?: return
        if (!state.value.policy.suggestionsAllowed) return
        val best = candidates.firstOrNull() ?: return
        val shift = state.value.isActive(ModifierKey.SHIFT)
        fun cased(w: String) = if (shift) w.replaceFirstChar { it.uppercase(Locale.ROOT) } else w
        lastSwipe = cased(best) + " "
        undo = null
        target.commitText(cased(best) + " ")
        releaseLatched()
        mutableState.update { it.copy(suggestions = candidates.drop(1).map(::cased)) }
    }

    private fun sendKey(target: EditorPort, key: SpecialKey, modifiers: Set<ModifierKey>) {
        if (key != SpecialKey.TAB || modifiers.isNotEmpty()) {
            target.sendKey(key, modifiers)
            return
        }
        val word = target.textBeforeCursor(40).takeLastWhile { !it.isWhitespace() }
        config.triggers[word]?.let {
            target.deleteAround(word.length, 0)
            target.commitText(it)
            return
        }
        when (config.tabMode) {
            TabMode.LITERAL -> target.sendKey(key, modifiers)
            TabMode.INDENT -> target.commitText(" ".repeat(config.indentSize))
            TabMode.NEXT_FIELD -> target.nextField()
        }
    }

    /** Tap: one-shot. Second quick tap: lock. Tap while active otherwise: off. */
    private fun toggle(key: ModifierKey) {
        val now = clock()
        val doubleTap = lastTap?.let { it.first == key && now - it.second <= DOUBLE_TAP_MS } == true
        lastTap = key to now
        val next = when (state.value.stateOf(key)) {
            ModifierState.INACTIVE -> ModifierState.LATCHED
            ModifierState.LATCHED -> if (doubleTap) ModifierState.LOCKED else ModifierState.INACTIVE
            else -> ModifierState.INACTIVE
        }
        setModifier(key, next)
    }

    private fun setModifier(key: ModifierKey, value: ModifierState) = mutableState.update {
        it.copy(
            modifiers = if (value == ModifierState.INACTIVE) it.modifiers - key else it.modifiers + (key to value),
        )
    }

    private fun releaseLatched() = mutableState.update { s ->
        s.copy(modifiers = s.modifiers.filterValues { it != ModifierState.LATCHED })
    }

    private companion object {
        const val DOUBLE_TAP_MS = 350L
        const val SEPARATORS = " .,!?;:"
        const val WORD_MARKS = "'ʼʻ‘’"
    }
}
