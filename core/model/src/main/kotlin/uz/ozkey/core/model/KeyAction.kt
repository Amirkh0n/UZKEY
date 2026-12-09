package uz.ozkey.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Everything a key can do. The hierarchy is sealed, so an imported layout can only
 * contain these actions: an unknown "type" fails to decode.
 */
@Serializable
sealed interface KeyAction {

    @Serializable
    @SerialName("text")
    data class CommitText(val text: String) : KeyAction

    @Serializable
    @SerialName("key")
    data class SendKey(val key: SpecialKey) : KeyAction

    @Serializable
    @SerialName("modifier")
    data class ToggleModifier(val modifier: ModifierKey) : KeyAction

    @Serializable
    @SerialName("lock")
    data class LockModifier(val modifier: ModifierKey) : KeyAction

    @Serializable
    @SerialName("layer")
    data class SwitchLayer(val layer: LayerId) : KeyAction

    @Serializable
    @SerialName("panel")
    data class OpenPanel(val panel: Panel) : KeyAction

    @Serializable
    @SerialName("language")
    data object NextLanguage : KeyAction

    @Serializable
    @SerialName("suggestion")
    data class AcceptSuggestion(val word: String) : KeyAction

    @Serializable
    @SerialName("backspace")
    data object Backspace : KeyAction

    @Serializable
    @SerialName("enter")
    data object Enter : KeyAction
}

@Serializable
enum class Panel { SNIPPETS, CLIPBOARD, PROFILES, EMOJI, EDIT, DEV_ROW, VOICE, SETTINGS }

@Serializable
enum class SpecialKey {
    ESCAPE, TAB, HOME, END, INSERT, FORWARD_DELETE, PAGE_UP, PAGE_DOWN, UP, DOWN, LEFT, RIGHT, BACKSPACE
}

@Serializable
enum class ModifierKey { CTRL, ALT, SHIFT, FN }

@Serializable
enum class LayerId { LETTERS, NUMBERS, SYMBOLS, DEVELOPER }
