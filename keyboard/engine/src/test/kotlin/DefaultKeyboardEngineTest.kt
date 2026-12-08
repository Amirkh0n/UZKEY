import org.junit.Assert.assertEquals
import org.junit.Test
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.ModifierState
import uz.ozkey.core.model.SpecialKey
import uz.ozkey.core.model.TabMode
import uz.ozkey.keyboard.engine.DefaultKeyboardEngine
import uz.ozkey.keyboard.engine.EditorPort
import uz.ozkey.keyboard.engine.InputPolicy
import uz.ozkey.keyboard.engine.TypingConfig

class DefaultKeyboardEngineTest {
    private val log = mutableListOf<String>()
    private var time = 0L
    private val editor = object : EditorPort {
        override fun commitText(text: String) = log.add("text:$text")
        override fun deleteBeforeCursor() = log.add("delete")
        override fun sendKey(key: SpecialKey, modifiers: Set<ModifierKey>) = log.add("key:$key$modifiers")
        override fun sendShortcut(char: Char, modifiers: Set<ModifierKey>) = log.add("shortcut:$char$modifiers")
        override fun nextField() = log.add("next")
        override fun performEnter() = log.add("enter")
    }
    private val engine = DefaultKeyboardEngine { time }.apply { onStartInput(InputPolicy.RESTRICTED, editor) }

    private fun type(s: String) = engine.dispatch(KeyAction.CommitText(s))
    private fun tap(m: ModifierKey) = engine.dispatch(KeyAction.ToggleModifier(m))
    private val tab = KeyAction.SendKey(SpecialKey.TAB)

    @Test
    fun `shift applies once to uzbek letters`() {
        tap(ModifierKey.SHIFT); type("ö"); type("ş")
        assertEquals(listOf("text:Ö", "text:ş"), log)
    }

    @Test
    fun `double tap locks and third tap unlocks`() {
        tap(ModifierKey.SHIFT); time += 100; tap(ModifierKey.SHIFT)
        type("ğ"); type("ç")
        assertEquals(ModifierState.LOCKED, engine.state.value.stateOf(ModifierKey.SHIFT))
        tap(ModifierKey.SHIFT); type("a")
        assertEquals(listOf("text:Ğ", "text:Ç", "text:a"), log)
    }

    @Test
    fun `ctrl turns a letter into a shortcut and ignores letters without key codes`() {
        tap(ModifierKey.CTRL); type("c")
        tap(ModifierKey.CTRL); type("ö")
        type("c")
        assertEquals(listOf("shortcut:c[CTRL]", "text:c"), log)
    }

    @Test
    fun `tab follows the configured mode`() {
        engine.dispatch(tab)
        engine.config = TypingConfig(TabMode.INDENT, 2); engine.dispatch(tab)
        engine.config = TypingConfig(TabMode.NEXT_FIELD); engine.dispatch(tab)
        assertEquals(listOf("key:TAB[]", "text:  ", "next"), log)
    }

    @Test
    fun `new field clears modifiers`() {
        tap(ModifierKey.CTRL)
        engine.onStartInput(InputPolicy.RESTRICTED, editor)
        type("a")
        assertEquals(listOf("text:a"), log)
    }

    @Test
    fun `fn remaps once and is not sent to the app`() {
        val left = KeyAction.SendKey(SpecialKey.LEFT)
        tap(ModifierKey.FN); engine.dispatch(left); engine.dispatch(left)
        tap(ModifierKey.FN); engine.dispatch(KeyAction.Backspace)
        assertEquals(listOf("key:HOME[]", "key:LEFT[]", "key:FORWARD_DELETE[]"), log)
    }

    @Test
    fun `locked shift stays for repeated selection`() {
        engine.dispatch(KeyAction.LockModifier(ModifierKey.SHIFT))
        repeat(2) { engine.dispatch(KeyAction.SendKey(SpecialKey.LEFT)) }
        assertEquals(listOf("key:LEFT[SHIFT]", "key:LEFT[SHIFT]"), log)
    }
}
