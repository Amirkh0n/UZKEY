package uz.ozkey.core.model

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class KeyActionSerializationTest {

    @Test
    fun `layout survives a round trip including uzbek letters`() {
        val keys = listOf("ö", "ğ", "ş", "ç", "Ö", "Ğ", "Ş", "Ç").map {
            KeyConfig(id = it, label = it, action = KeyAction.CommitText(it))
        } + KeyConfig(id = "esc", label = "ESC", action = KeyAction.SendKey(SpecialKey.ESCAPE))
        val layout = KeyboardLayout(1, "test", LayerId.LETTERS, listOf(KeyRow(keys)))

        val decoded = Json.decodeFromString<KeyboardLayout>(Json.encodeToString(layout))

        assertEquals(layout, decoded)
    }

    @Test
    fun `unknown action type is rejected`() {
        assertThrows(SerializationException::class.java) {
            Json.decodeFromString<KeyAction>("""{"type":"shell","text":"rm -rf /"}""")
        }
    }

    @Test
    fun `unknown field is rejected`() {
        assertThrows(SerializationException::class.java) {
            Json.decodeFromString<KeyAction>("""{"type":"enter","command":"x"}""")
        }
    }
}
