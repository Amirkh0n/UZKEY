package uz.ozkey.core.model

import kotlinx.serialization.json.Json

/** Guards every saved or imported layout. */
object LayoutValidator {
    const val MAX_FILE_CHARS = 64_000
    val WIDTH = 0.5f..6f
    val HEIGHT = 0.5f..2f
    const val MAX_ROWS = 6
    const val MAX_KEYS = 14
    const val MAX_LABEL = 12
    const val MAX_TEXT = 200

    /** Returns the first problem, or null when the layout is usable. */
    fun problem(layout: KeyboardLayout): String? {
        if (layout.schemaVersion != 1) return "schemaVersion"
        val maxRows = if (layout.layer == LayerId.DEVELOPER) 1 else MAX_ROWS
        if (layout.rows.size !in 1..maxRows) return "rows"
        if (layout.rows.any { it.keys.size !in 1..MAX_KEYS || it.heightWeight !in HEIGHT }) return "row"
        val keys = layout.rows.flatMap { it.keys }
        if (keys.map { it.id }.toSet().size != keys.size) return "duplicate id"
        for (key in keys) {
            if (key.id.length !in 1..40 || key.label.length !in 1..MAX_LABEL) return "label: ${key.id.take(40)}"
            if (key.widthWeight !in WIDTH) return "width: ${key.id}"
            // Control characters are refused: an imported "\n" could run a terminal command.
            val unsafe = listOfNotNull(key.action, key.longPressAction).filterIsInstance<KeyAction.CommitText>()
                .any { a -> a.text.length !in 1..MAX_TEXT || a.text.any(Char::isISOControl) }
            if (unsafe) return "text: ${key.id}"
        }
        // The user must always be able to leave this layer.
        val canLeave = keys.any { it.enabled && it.action is KeyAction.SwitchLayer }
        if (layout.layer != LayerId.DEVELOPER && !canLeave) return "no layer key"
        return null
    }

    /** Parses an imported file. Unknown actions and fields are rejected by the decoder. */
    fun parse(text: String): KeyboardLayout {
        require(text.length <= MAX_FILE_CHARS) { "file too large" }
        val layout = Json.decodeFromString<KeyboardLayout>(text)
        problem(layout)?.let { throw IllegalArgumentException(it) }
        return layout
    }
}
