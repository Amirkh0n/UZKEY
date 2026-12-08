package uz.ozkey.keyboard.engine

import kotlinx.coroutines.flow.StateFlow
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.ModifierState

/** Immutable state rendered by the keyboard view. */
data class KeyboardState(
    val layer: LayerId = LayerId.LETTERS,
    val modifiers: Map<ModifierKey, ModifierState> = emptyMap(),
    val policy: InputPolicy = InputPolicy.RESTRICTED,
)

/** Contract between the view/service and keyboard logic. Implemented in Sprint 1. */
interface KeyboardEngine {
    val state: StateFlow<KeyboardState>

    /** Called each time a text field gains focus. */
    fun onStartInput(policy: InputPolicy, editor: EditorPort)

    fun onFinishInput()

    fun dispatch(action: KeyAction)
}
