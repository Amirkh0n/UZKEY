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
        val typed = typedBy("letters") + layouts.single { it.id == "letters" }.rows.flatMap { it.keys }
            .mapNotNull { (it.longPressAction as? KeyAction.CommitText)?.text }
        assertTrue(typed.containsAll("abcdefghijklmnopqrstuvwxyzöğşçʼ".map { it.toString() }))
    }

    @Test
    fun `english layout has no uzbek letters`() {
        val typed = layouts.single { it.id == "letters_en" }.rows.flatMap { it.keys }
            .flatMap { listOfNotNull(it.action, it.longPressAction) }.mapNotNull { (it as? KeyAction.CommitText)?.text }
        assertTrue(typed.containsAll("abcdefghijklmnopqrstuvwxyz".map { it.toString() }))
        assertTrue(typed.none { it in listOf("ö", "ğ", "ş", "ç", "ʼ") })
    }

    @Test
    fun `russian layout covers the cyrillic alphabet`() {
        val keys = layouts.single { it.id == "letters_ru" }.rows.flatMap { it.keys }
        val typed = keys.flatMap { listOfNotNull(it.action, it.longPressAction) }
            .mapNotNull { (it as? KeyAction.CommitText)?.text }
        assertTrue(typed.containsAll("абвгдеёжзийклмнопрстуфхцчшщъыьэюя".map { it.toString() }))
    }

    private fun typedBy(id: String) = layouts.single { it.id == id }.rows.flatMap { it.keys }
        .mapNotNull { (it.action as? KeyAction.CommitText)?.text }
}
