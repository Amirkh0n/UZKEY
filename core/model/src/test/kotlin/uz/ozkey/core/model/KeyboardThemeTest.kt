package uz.ozkey.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardThemeTest {
    @Test
    fun `builtin themes are valid`() = assertTrue(KeyboardTheme.BUILTIN.values.all { it.isValid })

    @Test
    fun `broken custom theme falls back to the system theme`() {
        val broken = KeyboardTheme.GRAPHITE.copy(key = "red")
        assertEquals(KeyboardTheme.LIGHT, KeyboardTheme.resolve("custom", broken, dark = false))
        assertEquals(KeyboardTheme.GRAPHITE, KeyboardTheme.resolve("system", null, dark = true))
    }
}
