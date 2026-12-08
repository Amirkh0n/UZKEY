package uz.ozkey.keyboard.engine

import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.SpecialKey

/**
 * The engine's view of the target text field. The IME service implements it on top of
 * InputConnection (Sprint 1).
 *
 * A `true` result means the request was delivered, NOT that the target app acted on it:
 * Android does not report that.
 */
interface EditorPort {
    fun commitText(text: String): Boolean
    fun deleteBeforeCursor(): Boolean
    fun sendKey(key: SpecialKey, modifiers: Set<ModifierKey>): Boolean
    fun performEnter(): Boolean
}
