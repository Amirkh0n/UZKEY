package uz.ozkey.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Enables the real IME and taps its keys on the screen. */
@RunWith(AndroidJUnit4::class)
class TypingTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation = instrumentation.uiAutomation
    private val ime = "uz.ozkey.app/uz.ozkey.keyboard.service.OzkeyImeService"

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .use { it.readBytes().decodeToString() }

    private fun keyboardBounds(): Rect? {
        val window = automation.windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            ?: return null
        return Rect().also(window::getBoundsInScreen)
    }

    @Test
    fun typesUzbekLettersTabAndCtrl() {
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        // Emulators report a hardware keyboard, which can suppress the on-screen one.
        shell("settings put secure show_ime_with_hard_keyboard 1")
        val enabled = shell("ime enable $ime")
        val selected = shell("ime set $ime")

        ActivityScenario.launch(TypingTestActivity::class.java).use { scenario ->
            var bounds: Rect? = null
            repeat(100) {
                if (bounds == null || bounds.height() < 100) {
                    scenario.onActivity {
                        it.getSystemService(InputMethodManager::class.java).showSoftInput(it.field, 0)
                    }
                    SystemClock.sleep(200)
                    bounds = keyboardBounds()
                }
            }
            SystemClock.sleep(1000)
            val area = checkNotNull(keyboardBounds()) {
                val dump = shell("dumpsys input_method").lines()
                    .filter { Regex("mCurMethodId|mCurId|mInputShown|mShowRequested|mWindowVisible").containsMatchIn(it) }
                "keyboard did not appear: $enabled $selected windows=${automation.windows.map { it.type }} $dump"
            }

            val metrics = instrumentation.targetContext.resources.displayMetrics
            val toolbar = 40 * metrics.density
            val row = 200 * metrics.density / 4
            // The navigation bar inset, if any, lies below the rows, so measure from the top.
            // The profile row is above the developer row, so offsets below skip it.
            val top = area.bottom - area.height().toFloat() + toolbar
            fun tap(x: Float, y: Float) {
                shell("input tap ${(area.left + x * area.width()).toInt()} ${y.toInt()}")
                SystemClock.sleep(250)
            }
            fun letters(index: Int, x: Float) = tap(x, top + toolbar + row * (index + 0.5f))
            // ESC TAB CTRL ALT FN LEFT UP DOWN RIGHT
            fun toolbarKey(index: Int) = tap((index + 0.5f) / 9, top + toolbar / 2)
            fun text(): String {
                var value = ""
                SystemClock.sleep(500)
                scenario.onActivity { value = it.field.text.toString() }
                return value
            }

            // Rows have 10, 10, 11 units; row 1/2 keys are 1 unit wide, centred.
            fun k(i: Int) = (i + 1f) / 11 // centre of the i-th unit key in a 10-key row
            letters(0, k(0)) // q
            letters(2, 9f / 11) // ö
            letters(2, 0.75f / 11) // shift
            letters(0, k(1)) // Ş
            toolbarKey(1) // TAB
            assertEquals("qöŞ\t", text())

            toolbarKey(2) // CTRL
            letters(1, k(0)) // a: select all
            letters(2, 3.0f / 11) // x replaces the selection
            assertEquals("x", text())

            letters(0, k(0)) // q -> "xq"
            toolbarKey(4) // FN
            toolbarKey(5) // HOME
            letters(0, k(3)) // r -> "rxq"
            assertEquals("rxq", text())

            toolbarKey(4) // FN
            toolbarKey(8) // END
            letters(2, 0.75f / 11) // shift
            toolbarKey(5) // SHIFT+LEFT selects "q"
            letters(0, k(2)) // e replaces it
            assertEquals("rxe", text())
        }
        shell("ime reset")
    }
}
