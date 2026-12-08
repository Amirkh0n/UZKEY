package uz.ozkey.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val GraphiteDark = darkColorScheme(
    primary = Color(0xFF7FD1C1),
    onPrimary = Color(0xFF00382F),
    background = Color(0xFF121416),
    onBackground = Color(0xFFE3E5E8),
    surface = Color(0xFF121416),
    onSurface = Color(0xFFE3E5E8),
    surfaceVariant = Color(0xFF2A2E33),
    onSurfaceVariant = Color(0xFFC3C7CD),
)

private val GraphiteLight = lightColorScheme(
    primary = Color(0xFF00695A),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F8F9),
    onBackground = Color(0xFF191C1E),
    surface = Color(0xFFF7F8F9),
    onSurface = Color(0xFF191C1E),
    surfaceVariant = Color(0xFFE1E4E8),
    onSurfaceVariant = Color(0xFF44484E),
)

/** Theme of the Studio app. Keyboard themes are separate (Sprint 4). */
@Composable
fun OzkeyTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) GraphiteDark else GraphiteLight, content = content)
}
