import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.LayoutValidator

class BuiltinLayoutsTest {
    private val layouts = File("src/main/assets/layouts").listFiles()!!.map { LayoutValidator.parse(it.readText()) }

    @Test
    fun `every layer ships a valid layout`() {
        assertEquals(LayerId.entries.toSet(), layouts.map { it.layer }.toSet())
    }

    @Test
    fun `letters contain the whole latin alphabet and uzbek letters`() {
        val typed = layouts.single { it.layer == LayerId.LETTERS }.rows.flatMap { it.keys }
            .mapNotNull { (it.action as? KeyAction.CommitText)?.text }
        assertTrue(typed.containsAll("abcdefghijklmnopqrstuvwxyzöğşçʼ".map { it.toString() }))
    }
}
