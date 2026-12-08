package uz.ozkey.core.model

/** Global settings. Per-profile overrides live in the database. */
data class KeyboardSettings(
    val activeProfileId: Long? = null,
    val activeThemeId: Long? = null,
    val heightPortraitDp: Int = 220,
    val heightLandscapeDp: Int = 170,
    val widthPercent: Int = 100,
    val developerMode: Boolean = false,
    val autocorrect: Boolean = true,
    val sound: Boolean = false,
    val vibration: Boolean = true,
    val oneHandMode: OneHandMode = OneHandMode.OFF,
    val tabMode: TabMode = TabMode.LITERAL,
    val indentSize: Int = 4,
    val activeLanguage: String = "uz",
    val specialLetterPlacement: SpecialLetterPlacement = SpecialLetterPlacement.SEPARATE_KEYS,
    /** Off until the user opts in: clipboard history can hold sensitive text. */
    val clipboardHistory: Boolean = false,
) {
    /** Returns a copy with every number inside its allowed range. */
    fun sanitized(): KeyboardSettings = copy(
        heightPortraitDp = heightPortraitDp.coerceIn(HEIGHT_DP),
        heightLandscapeDp = heightLandscapeDp.coerceIn(HEIGHT_DP),
        widthPercent = widthPercent.coerceIn(WIDTH_PERCENT),
        indentSize = indentSize.coerceIn(INDENT_SIZE),
    )

    companion object {
        val HEIGHT_DP = 150..300
        val WIDTH_PERCENT = 70..100
        val INDENT_SIZE = 1..8
    }
}

enum class OneHandMode { OFF, LEFT, RIGHT }

enum class TabMode { LITERAL, INDENT, NEXT_FIELD }

/** How Ö, Ğ, Ş, Ç are reached. LONG_PRESS becomes selectable after Sprint 1. */
enum class SpecialLetterPlacement { SEPARATE_KEYS, LONG_PRESS }
