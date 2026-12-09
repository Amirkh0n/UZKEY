package uz.ozkey.core.model

/** Global settings. Per-profile overrides live in the database. */
data class KeyboardSettings(
    val activeProfileId: Long? = null,
    val themeId: String = KeyboardTheme.SYSTEM,
    val heightPortraitDp: Int = 200,
    val heightLandscapeDp: Int = 170,
    val widthPercent: Int = 100,
    val widthLandscapePercent: Int = 100,
    val keySpacingDp: Int = 4,
    val cornerRadiusDp: Int = 6,
    val fontSizeSp: Int = 20,
    val keyFont: KeyFont = KeyFont.DEFAULT,
    val keyOpacityPercent: Int = 100,
    val developerMode: Boolean = true,
    val autocorrect: Boolean = true,
    val autoCapitalize: Boolean = true,
    val sound: Boolean = false,
    val vibration: Boolean = true,
    val oneHandMode: OneHandMode = OneHandMode.OFF,
    val tabMode: TabMode = TabMode.LITERAL,
    val indentSize: Int = 4,
    val activeLanguage: String = "uz",
    val specialLetterPlacement: SpecialLetterPlacement = SpecialLetterPlacement.SEPARATE_KEYS,
    /** Off until the user opts in: clipboard history can hold sensitive text. */
    val clipboardHistory: Boolean = false,
    val swipeTyping: Boolean = false,
    /** Applies per-app profile rules. */
    val appProfiles: Boolean = true,
) {
    /** Returns a copy with every number inside its allowed range. */
    fun sanitized(): KeyboardSettings = copy(
        heightPortraitDp = heightPortraitDp.coerceIn(HEIGHT_DP),
        heightLandscapeDp = heightLandscapeDp.coerceIn(HEIGHT_DP),
        widthPercent = widthPercent.coerceIn(WIDTH_PERCENT),
        widthLandscapePercent = widthLandscapePercent.coerceIn(WIDTH_PERCENT),
        keySpacingDp = keySpacingDp.coerceIn(SPACING_DP),
        cornerRadiusDp = cornerRadiusDp.coerceIn(RADIUS_DP),
        fontSizeSp = fontSizeSp.coerceIn(FONT_SP),
        keyOpacityPercent = keyOpacityPercent.coerceIn(OPACITY_PERCENT),
        indentSize = indentSize.coerceIn(INDENT_SIZE),
    )

    companion object {
        val HEIGHT_DP = 150..300
        val WIDTH_PERCENT = 70..100
        val INDENT_SIZE = 1..8
        val SPACING_DP = 0..12
        val RADIUS_DP = 0..24
        val FONT_SP = 12..28
        val OPACITY_PERCENT = 30..100
    }
}

enum class KeyFont { DEFAULT, SERIF, MONOSPACE }

enum class OneHandMode { OFF, LEFT, RIGHT }

enum class TabMode { LITERAL, INDENT, NEXT_FIELD }

/** How Ö, Ğ, Ş, Ç are reached. LONG_PRESS becomes selectable after Sprint 1. */
enum class SpecialLetterPlacement { SEPARATE_KEYS, LONG_PRESS }
