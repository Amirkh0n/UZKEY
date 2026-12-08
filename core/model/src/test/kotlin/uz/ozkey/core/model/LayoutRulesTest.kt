package uz.ozkey.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LayoutRulesTest {
    private fun key(id: String, action: KeyAction = KeyAction.CommitText(id)) = KeyConfig(id, id, action)
    private val abc = key("abc", KeyAction.SwitchLayer(LayerId.NUMBERS))
    private val layout = KeyboardLayout(1, "t", LayerId.LETTERS, listOf(KeyRow(listOf(key("a"), key("b"))), KeyRow(listOf(abc))))

    @Test
    fun `edits swap add and remove`() {
        val swapped = layout.swapKeys(KeyPosition(0, 0), KeyPosition(1, 0))
        assertEquals("abc", swapped.rows[0].keys[0].id)
        val added = layout.addKeyAfter(KeyPosition(0, 0))
        assertEquals(listOf("a", "custom1", "b"), added.rows[0].keys.map { it.id })
        assertEquals(1, layout.removeKey(KeyPosition(1, 0)).rows.size)
    }

    @Test
    fun `validator rejects control text and a layer with no exit`() {
        assertNull(LayoutValidator.problem(layout))
        val enter = layout.replaceKey(KeyPosition(0, 0), key("a", KeyAction.CommitText("rm -rf /\n")))
        assertNotNull(LayoutValidator.problem(enter))
        assertNotNull(LayoutValidator.problem(layout.removeKey(KeyPosition(1, 0))))
    }
}
