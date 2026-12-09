package uz.ozkey.keyboard.engine

import kotlinx.coroutines.flow.StateFlow
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.ModifierState
import uz.ozkey.core.model.TabMode

/** Immutable state rendered by the keyboard view. */
data class KeyboardState(
    val layer: LayerId = LayerId.LETTERS,
    val modifiers: Map<ModifierKey, ModifierState> = emptyMap(),
    val policy: InputPolicy = InputPolicy.RESTRICTED,
    val suggestions: List<String> = emptyList(),
) {
    fun stateOf(key: ModifierKey) = modifiers[key] ?: ModifierState.INACTIVE
    fun isActive(key: ModifierKey) = stateOf(key) != ModifierState.INACTIVE
}

data class TypingConfig(
    val tabMode: TabMode = TabMode.LITERAL,
    val indentSize: Int = 4,
    val autoPairing: Boolean = false,
    val pairAngleBrackets: Boolean = false,
    /** Trigger word to snippet content; the word expands when TAB follows it. */
    val triggers: Map<String, String> = emptyMap(),
    /** Null turns suggestions, autocorrect and learning off (programming profiles). */
    val suggester: Suggester? = null,
    val autocorrect: Boolean = false,
    /** Shifts the next letter at the start of a field and after . ! ? or a new line. */
    val autoCapitalize: Boolean = false,
    /** Receives finished words where learning is allowed. */
    val onWord: (String) -> Unit = {},
)

interface KeyboardEngine {
    val state: StateFlow<KeyboardState>
    var config: TypingConfig

    /** Called each time a text field gains focus. */
    fun onStartInput(policy: InputPolicy, editor: EditorPort, layer: LayerId = LayerId.LETTERS)

    fun onFinishInput()

    fun dispatch(action: KeyAction)

    /** Inserts snippet or clipboard text. Multi-line text is refused in terminals. */
    fun insert(text: String)

    /** Types the best swipe candidate; the others become suggestions that replace it. */
    fun swipe(candidates: List<String>)
}
