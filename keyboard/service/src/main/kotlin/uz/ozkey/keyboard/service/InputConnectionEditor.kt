package uz.ozkey.keyboard.service

import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.SpecialKey
import uz.ozkey.keyboard.engine.EditorPort

/** The connection is fetched on every call because it can change or vanish at any time. */
class InputConnectionEditor(
    private val connection: () -> InputConnection?,
    private val info: EditorInfo,
) : EditorPort {

    private val raw = isRawField(info.inputType)

    override fun commitText(text: String) = connection()?.commitText(text, 1) == true

    override fun commitPair(open: String, close: String): Boolean {
        val target = connection() ?: return false
        // Cursor position 0 means "before the inserted text".
        return target.commitText(open, 1) && (close.isEmpty() || target.commitText(close, 0))
    }

    override fun textBeforeCursor(length: Int) =
        if (raw) "" else connection()?.getTextBeforeCursor(length, 0)?.toString().orEmpty()

    override fun textAfterCursor(length: Int) =
        if (raw) "" else connection()?.getTextAfterCursor(length, 0)?.toString().orEmpty()

    override fun deleteAround(before: Int, after: Int) =
        connection()?.deleteSurroundingText(before, after) == true

    override fun deleteBeforeCursor(): Boolean {
        val target = connection() ?: return false
        if (raw) return press(KeyEvent.KEYCODE_DEL, emptySet())
        return if (target.getSelectedText(0).isNullOrEmpty()) {
            target.deleteSurroundingTextInCodePoints(1, 0)
        } else {
            target.commitText("", 1)
        }
    }

    override fun sendKey(key: SpecialKey, modifiers: Set<ModifierKey>): Boolean {
        if (key == SpecialKey.TAB && modifiers.isEmpty() && !raw) return commitText("\t")
        return press(keyCode(key), modifiers)
    }

    override fun sendShortcut(char: Char, modifiers: Set<ModifierKey>): Boolean {
        // Text widgets handle these reliably through the context menu; terminals need key events.
        if (!raw && modifiers == setOf(ModifierKey.CTRL)) {
            val menuAction = when (char) {
                'a' -> android.R.id.selectAll
                'c' -> android.R.id.copy
                'x' -> android.R.id.cut
                'v' -> android.R.id.paste
                else -> null
            }
            if (menuAction != null) return connection()?.performContextMenuAction(menuAction) == true
        }
        val code = when (char) {
            in 'a'..'z' -> KeyEvent.KEYCODE_A + (char - 'a')
            in '0'..'9' -> KeyEvent.KEYCODE_0 + (char - '0')
            else -> KeyEvent.KEYCODE_SPACE
        }
        return press(code, modifiers)
    }

    override fun nextField() = connection()?.performEditorAction(EditorInfo.IME_ACTION_NEXT) == true

    override fun performEnter(): Boolean {
        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val useAction = info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 &&
            action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED
        return if (useAction) {
            connection()?.performEditorAction(action) == true
        } else {
            press(KeyEvent.KEYCODE_ENTER, emptySet())
        }
    }

    /**
     * Presses the modifier keys around the key, as a hardware keyboard does. Some widgets
     * (shift-selection) and terminals look at those events and not only at the meta state.
     */
    private fun press(code: Int, modifiers: Set<ModifierKey>): Boolean {
        val target = connection() ?: return false
        val time = SystemClock.uptimeMillis()
        var meta = 0
        fun send(action: Int, keyCode: Int) = target.sendKeyEvent(
            KeyEvent(
                time, SystemClock.uptimeMillis(), action, keyCode, 0, meta,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE,
            ),
        )
        for (modifier in modifiers) {
            val (keyCode, flags) = modifierKey(modifier)
            meta = meta or flags
            send(KeyEvent.ACTION_DOWN, keyCode)
        }
        val delivered = send(KeyEvent.ACTION_DOWN, code) and send(KeyEvent.ACTION_UP, code)
        for (modifier in modifiers.reversed()) {
            val (keyCode, flags) = modifierKey(modifier)
            meta = meta and flags.inv()
            send(KeyEvent.ACTION_UP, keyCode)
        }
        return delivered
    }

    private fun modifierKey(key: ModifierKey): Pair<Int, Int> = when (key) {
        ModifierKey.CTRL -> KeyEvent.KEYCODE_CTRL_LEFT to (KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON)
        ModifierKey.ALT -> KeyEvent.KEYCODE_ALT_LEFT to (KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON)
        ModifierKey.SHIFT -> KeyEvent.KEYCODE_SHIFT_LEFT to (KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
        ModifierKey.FN -> KeyEvent.KEYCODE_FUNCTION to KeyEvent.META_FUNCTION_ON
    }

    private fun keyCode(key: SpecialKey) = when (key) {
        SpecialKey.ESCAPE -> KeyEvent.KEYCODE_ESCAPE
        SpecialKey.TAB -> KeyEvent.KEYCODE_TAB
        SpecialKey.HOME -> KeyEvent.KEYCODE_MOVE_HOME
        SpecialKey.END -> KeyEvent.KEYCODE_MOVE_END
        SpecialKey.INSERT -> KeyEvent.KEYCODE_INSERT
        SpecialKey.FORWARD_DELETE -> KeyEvent.KEYCODE_FORWARD_DEL
        SpecialKey.PAGE_UP -> KeyEvent.KEYCODE_PAGE_UP
        SpecialKey.PAGE_DOWN -> KeyEvent.KEYCODE_PAGE_DOWN
        SpecialKey.UP -> KeyEvent.KEYCODE_DPAD_UP
        SpecialKey.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
        SpecialKey.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
        SpecialKey.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
        SpecialKey.BACKSPACE -> KeyEvent.KEYCODE_DEL
    }
}
