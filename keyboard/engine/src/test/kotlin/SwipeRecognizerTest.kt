import org.junit.Assert.assertEquals
import org.junit.Test
import uz.ozkey.keyboard.engine.Point
import uz.ozkey.keyboard.engine.SwipeRecognizer

class SwipeRecognizerTest {
    private val keys = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm").flatMapIndexed { row, letters ->
        letters.mapIndexed { i, c -> c to Point(i * 10f + row * 5f, row * 15f) }
    }.toMap()

    @Test
    fun `trace through the letters finds the word`() {
        val trace = "cat".map { keys.getValue(it) }
        val found = SwipeRecognizer.recognize(trace, keys, 10f, listOf("cut", "cat", "dog", "coat"))
        assertEquals("cat", found.first())
    }
}
