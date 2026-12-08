import android.text.InputType
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.LayerId
import uz.ozkey.keyboard.service.policyFor

class LayoutsAndPolicyTest {
    private val layouts = File("src/main/assets/layouts").listFiles()!!
        .map { Json.decodeFromString<KeyboardLayout>(it.readText()) }

    @Test
    fun `every layer exists with unique key ids`() {
        assertEquals(LayerId.entries.toSet(), layouts.map { it.layer }.toSet())
        layouts.forEach { layout ->
            val ids = layout.rows.flatMap { it.keys }.map { it.id }
            assertEquals(layout.id, ids.size, ids.toSet().size)
        }
    }

    @Test
    fun `letters contain the whole latin alphabet and uzbek letters`() {
        val typed = layouts.single { it.layer == LayerId.LETTERS }.rows.flatMap { it.keys }
            .mapNotNull { (it.action as? KeyAction.CommitText)?.text }
        assertTrue(typed.containsAll("abcdefghijklmnopqrstuvwxyzöğşçʼ".map { it.toString() }))
    }

    @Test
    fun `password is restricted and terminal keeps developer keys`() {
        val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        assertFalse(policyFor(password, 0).developerModeAllowed)
        assertFalse(policyFor(password, 0).suggestionsAllowed)
        assertTrue(policyFor(InputType.TYPE_NULL, 0).developerModeAllowed)
    }
}
