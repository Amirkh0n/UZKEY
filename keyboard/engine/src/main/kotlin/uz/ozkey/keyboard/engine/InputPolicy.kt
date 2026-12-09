package uz.ozkey.keyboard.engine

/**
 * What is allowed in the focused field. The service derives it from EditorInfo,
 * so password and no-learning rules are decided in one place.
 */
data class InputPolicy(
    val suggestionsAllowed: Boolean,
    val learningAllowed: Boolean,
    val clipboardHistoryAllowed: Boolean,
    val developerModeAllowed: Boolean,
    val rawTerminal: Boolean = false,
    /** The field asks for a capital at the start of sentences. */
    val capSentences: Boolean = false,
) {
    companion object {
        /** Used for password fields and whenever the field type is unknown. */
        val RESTRICTED = InputPolicy(
            suggestionsAllowed = false,
            learningAllowed = false,
            clipboardHistoryAllowed = false,
            developerModeAllowed = false,
        )
    }
}
