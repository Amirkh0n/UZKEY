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
import uz.ozkey.keyboard.engine.Suggester
import uz.ozkey.keyboard.engine.TypingConfig

class DefaultKeyboardEngineTest {
    private val log = mutableListOf<String>()
    private var time = 0L
    private var before = ""
    private var after = ""
    private val editor = object : EditorPort {
        override fun commitText(text: String) = log.add("text:$text")
        override fun commitPair(open: String, close: String) = log.add("pair:$open$close")
        override fun textBeforeCursor(length: Int) = before
        override fun textAfterCursor(length: Int) = after
        override fun deleteAround(before: Int, after: Int) = log.add("cut:$before,$after")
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
    fun `words typed twice are suggested`() {
        val suggester = Suggester(emptyList(), emptyMap(), false)
        suggester.record("salomat"); assertEquals(emptyList<String>(), suggester.suggest("sal"))
        suggester.record("Salomat"); suggester.record("saloon"); suggester.record("saloon"); suggester.record("saloon")
        assertEquals(listOf("saloon", "salomat"), suggester.suggest("sal"))
    }

    @Test
    fun `shift latches at the start of a sentence`() {
        val policy = InputPolicy.RESTRICTED.copy(capSentences = true)
        engine.config = TypingConfig(autoCapitalize = true)
        before = ""
        engine.onStartInput(policy, editor)
        assertEquals(ModifierState.LATCHED, engine.state.value.stateOf(ModifierKey.SHIFT))
        before = "a"; type("a")
        assertEquals(ModifierState.INACTIVE, engine.state.value.stateOf(ModifierKey.SHIFT))
        before = "Salom. "; type(" ")
        assertEquals(ModifierState.LATCHED, engine.state.value.stateOf(ModifierKey.SHIFT))
        before = "Salom."; type("x")
        assertEquals(ModifierState.INACTIVE, engine.state.value.stateOf(ModifierKey.SHIFT))
    }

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

    @Test
    fun `auto pairing pairs, deletes both and leaves apostrophes alone`() {
        engine.config = TypingConfig(autoPairing = true)
        type("(")
        before = "("; after = ")"; engine.dispatch(KeyAction.Backspace)
        before = "o"; after = ""; type("'")
        assertEquals(listOf("pair:()", "cut:1,1", "text:'"), log)
    }

    @Test
    fun `tab expands a snippet trigger`() {
        engine.config = TypingConfig(triggers = mapOf("def" to "def f():"))
        before = "x = def"; engine.dispatch(tab)
        assertEquals(listOf("cut:3,0", "text:def f():"), log)
    }

    @Test
    fun `terminal refuses multi line insert`() {
        engine.onStartInput(InputPolicy.RESTRICTED.copy(rawTerminal = true), editor)
        engine.insert("ls\nrm x"); engine.insert("ls")
        assertEquals(listOf("text:ls"), log)
    }

    @Test
    fun `autocorrect replaces on space and backspace restores`() {
        engine.onStartInput(InputPolicy.RESTRICTED.copy(suggestionsAllowed = true), editor)
        engine.config = TypingConfig(suggester = Suggester(listOf("the"), emptyMap(), true), autocorrect = true)
        before = "teh"; type(" ")
        before = "the "; engine.dispatch(KeyAction.Backspace)
        assertEquals(listOf("cut:3,0", "text:the", "text: ", "cut:4,0", "text:teh "), log)
    }
}
