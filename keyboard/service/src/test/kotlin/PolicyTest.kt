import android.text.InputType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.ozkey.keyboard.service.policyFor

class PolicyTest {
    @Test
    fun `password is restricted and terminal keeps developer keys`() {
        val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        assertFalse(policyFor(password, 0).developerModeAllowed)
        assertFalse(policyFor(password, 0).suggestionsAllowed)
        assertTrue(policyFor(InputType.TYPE_NULL, 0).developerModeAllowed)
    }
}
