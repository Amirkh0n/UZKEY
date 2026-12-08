package uz.ozkey.keyboard.engine

internal object AutoPair {
    private val PAIRS = mapOf("(" to ")", "{" to "}", "[" to "]", "\"" to "\"", "'" to "'", "`" to "`")

    private fun pairs(angle: Boolean) = if (angle) PAIRS + ("<" to ">") else PAIRS

    /** Handles [typed] and returns true, or returns false to type it normally. */
    fun type(editor: EditorPort, typed: String, angle: Boolean): Boolean {
        val pairs = pairs(angle)
        val next = editor.textAfterCursor(1)
        // Typing a closer that is already there only moves over it.
        if (typed in pairs.values && next == typed) return editor.commitPair(typed, "") && editor.deleteAround(0, 1)
        val close = pairs[typed] ?: return false
        // Not before a word, and quotes not after one (apostrophes, closing quotes).
        if (next.firstOrNull()?.isLetterOrDigit() == true) return false
        if (typed == close && editor.textBeforeCursor(1).firstOrNull()?.isLetterOrDigit() == true) return false
        return editor.commitPair(typed, close)
    }

    fun backspace(editor: EditorPort, angle: Boolean): Boolean {
        val before = editor.textBeforeCursor(1)
        val close = pairs(angle)[before] ?: return false
        if (editor.textAfterCursor(1) != close) return false
        return editor.deleteAround(1, 1)
    }
}
