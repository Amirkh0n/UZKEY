package uz.ozkey.keyboard.service

import android.content.res.Configuration
import android.graphics.Typeface
import uz.ozkey.core.model.KeyFont
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.KeyboardTheme
import uz.ozkey.core.model.OneHandMode

/** Everything about the look of the keyboard, resolved for the current screen. */
data class KeyboardStyle(
    val theme: KeyboardTheme,
    val rowsHeightDp: Int,
    val widthPercent: Int,
    val oneHandMode: OneHandMode,
    val keySpacingDp: Int,
    val cornerRadiusDp: Int,
    val fontSizeSp: Int,
    val typeface: Typeface,
    val keyOpacityPercent: Int,
    val developerRow: Boolean,
) {
    companion object {
        fun from(settings: KeyboardSettings, custom: KeyboardTheme?, configuration: Configuration): KeyboardStyle {
            val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val dark = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            return KeyboardStyle(
                theme = KeyboardTheme.resolve(settings.themeId, custom, dark),
                rowsHeightDp = if (landscape) settings.heightLandscapeDp else settings.heightPortraitDp,
                widthPercent = if (landscape) settings.widthLandscapePercent else settings.widthPercent,
                oneHandMode = settings.oneHandMode,
                keySpacingDp = settings.keySpacingDp,
                cornerRadiusDp = settings.cornerRadiusDp,
                fontSizeSp = settings.fontSizeSp,
                typeface = when (settings.keyFont) {
                    KeyFont.DEFAULT -> Typeface.DEFAULT
                    KeyFont.SERIF -> Typeface.SERIF
                    KeyFont.MONOSPACE -> Typeface.MONOSPACE
                },
                keyOpacityPercent = settings.keyOpacityPercent,
                developerRow = settings.developerMode,
            )
        }
    }
}
