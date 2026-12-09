package uz.ozkey.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Colors are "#RRGGBB" or "#AARRGGBB". [backgroundEnd] differing from [background] draws a gradient. */
@Serializable
data class KeyboardTheme(
    val background: String,
    val backgroundEnd: String,
    val key: String,
    val keyText: String,
    val specialText: String,
    val accent: String,
    val pressed: String,
    val border: String,
) {
    fun colors() = listOf(background, backgroundEnd, key, keyText, specialText, accent, pressed, border)

    val isValid get() = colors().all(HEX::matches)

    companion object {
        private val HEX = Regex("#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})")

        const val SYSTEM = "system"
        const val CUSTOM = "custom"

        private fun theme(vararg c: String) = KeyboardTheme(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7])

        val GRAPHITE = theme("#121416", "#121416", "#2A2E33", "#E3E5E8", "#7FD1C1", "#00897B", "#4DB6AC", "#00000000")
        val LIGHT = theme("#E1E4E8", "#E1E4E8", "#FFFFFF", "#191C1E", "#00695A", "#00897B", "#4DB6AC", "#00000000")

        val OZKEY = theme("#0B0B14", "#0B0B14", "#1E1E2A", "#F1F1F7", "#B794F6", "#3A3A52", "#7C3AED", "#33FFFFFF")

        val BUILTIN: Map<String, KeyboardTheme> = mapOf(
            "ozkey" to OZKEY,
            "graphite" to GRAPHITE,
            "light" to LIGHT,
            "oled" to theme("#000000", "#000000", "#101010", "#E0E0E0", "#7FD1C1", "#00695C", "#26806F", "#262626"),
            "terminal" to theme("#000000", "#001A00", "#06140A", "#33FF66", "#B6FF5C", "#0B6B2C", "#12913C", "#1E5C30"),
            "neon" to theme("#0B0221", "#240046", "#1A0B3B", "#E0F7FF", "#FF2BD6", "#7B2CBF", "#00B4D8", "#00E5FF"),
        )

        fun resolve(id: String, custom: KeyboardTheme?, dark: Boolean): KeyboardTheme =
            BUILTIN[id] ?: custom?.takeIf { id == CUSTOM && it.isValid } ?: if (dark) OZKEY else LIGHT
    }
}

interface ThemeRepository {
    val custom: Flow<KeyboardTheme?>

    /** @throws IllegalArgumentException when a color is malformed. */
    suspend fun saveCustom(theme: KeyboardTheme)
}
