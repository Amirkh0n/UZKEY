package uz.ozkey.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileSelectionTest {
    private val rules = mapOf("com.termux" to 2L)

    @Test
    fun `override beats rule beats global`() {
        assertEquals(2L, selectProfile("com.termux", rules, true, null, 1))
        assertEquals(1L, selectProfile("com.termux", rules, false, null, 1))
        assertEquals(null, selectProfile("com.termux", rules, true, "com.termux" to null, 1))
        assertEquals(1L, selectProfile("org.telegram", rules, true, "com.termux" to 3L, 1))
    }
}
