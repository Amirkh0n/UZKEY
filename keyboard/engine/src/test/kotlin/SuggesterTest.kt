import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uz.ozkey.keyboard.engine.Suggester

class SuggesterTest {
    private val english = Suggester(listOf("the", "hello", "help", "held"), mapOf("zzyx" to 2, "once" to 1), true)

    @Test
    fun `completes by frequency and keeps case`() {
        assertEquals(listOf("Hello", "Help", "Held"), english.suggest("He"))
        assertEquals(listOf("zzyx"), english.suggest("zz"))
        assertEquals(emptyList<String>(), english.suggest("onc"))
    }

    @Test
    fun `corrects one edit only for unknown words`() {
        assertEquals("hello", english.correction("helo"))
        assertEquals("the", english.correction("teh"))
        assertNull(english.correction("help"))
    }

    @Test
    fun `old and plain uzbek spellings find new letters`() {
        val uzbek = Suggester(listOf("özbek", "şahar"), emptyMap(), false)
        assertEquals(listOf("özbek"), uzbek.suggest("o‘zb"))
        assertEquals(listOf("şahar"), uzbek.suggest("shah"))
        assertEquals(listOf("özbek"), uzbek.suggest("ozb"))
        assertNull(uzbek.correction("ozbe"))
    }
}
