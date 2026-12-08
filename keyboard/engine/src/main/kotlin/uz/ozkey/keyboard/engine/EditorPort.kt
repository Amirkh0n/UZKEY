package uz.ozkey.keyboard.engine

import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.SpecialKey

/**
 * The engine's view of the target text field.
 *
 * A `true` result means the request was delivered, NOT that the target app acted on it.
 */
interface EditorPort {
    fun commitText(text: String): Boolean

    /** Inserts both and leaves the cursor between them. */
    fun commitPair(open: String, close: String): Boolean

    /** Empty when the field does not expose its text (terminals). */
    fun textBeforeCursor(length: Int): String
    fun textAfterCursor(length: Int): String

    /** Deletes [before] and [after] characters around the cursor. */
    fun deleteAround(before: Int, after: Int): Boolean
    fun deleteBeforeCursor(): Boolean
    fun sendKey(key: SpecialKey, modifiers: Set<ModifierKey>): Boolean

    /** A modifier combination such as CTRL+C. [char] is a Latin letter or digit. */
    fun sendShortcut(char: Char, modifiers: Set<ModifierKey>): Boolean
    fun nextField(): Boolean
    fun performEnter(): Boolean
}
