package uz.ozkey.keyboard.service

import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import androidx.emoji2.emojipicker.EmojiPickerView
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.KeyConfig
import uz.ozkey.core.model.Panel
import uz.ozkey.core.model.Profile
import uz.ozkey.core.model.KeyboardTheme

/** The toolbar above the keys: profile chip, panels, tools, then the profile's quick words. */
internal fun profileKeys(profile: Profile?, voice: Boolean = false): List<KeyConfig> {
    fun panel(id: String, label: String, panel: Panel, weight: Float = 1f) =
        KeyConfig(id, label, KeyAction.OpenPanel(panel), widthWeight = weight)
    return listOfNotNull(
        panel("p-profile", "</> ${profile?.name ?: "Kundalik"} ▾", Panel.PROFILES, 3f),
        panel("p-snippets", "{ }", Panel.SNIPPETS),
        panel("p-clipboard", "📋", Panel.CLIPBOARD),
        panel("p-emoji", "☺", Panel.EMOJI),
        panel("p-edit", "✂", Panel.EDIT),
        panel("p-dev", ">_", Panel.DEV_ROW),
        panel("p-voice", "🎤", Panel.VOICE).takeIf { voice },
        panel("p-settings", "⚙", Panel.SETTINGS),
    ) + profile?.quickKeys.orEmpty().mapIndexed { i, word ->
        KeyConfig("q$i", word, KeyAction.CommitText(word), widthWeight = 1.2f)
    }
}

internal class PanelEntry(val title: String, val onClick: () -> Unit, val onLongClick: (() -> Unit)? = null)

/** A scrollable list shown in place of the keys. */
internal fun panelView(
    context: Context,
    entries: List<PanelEntry>,
    action: PanelEntry?,
    theme: KeyboardTheme,
    close: () -> Unit,
): View {
    val padding = (12 * context.resources.displayMetrics.density).toInt()
    val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    fun row(text: String, color: String, click: (() -> Unit)?, long: (() -> Unit)? = null) {
        list.addView(
            TextView(context).apply {
                this.text = text
                textSize = 16f
                maxLines = 2
                setTextColor(Color.parseColor(color))
                setPadding(padding, padding, padding, padding)
                setOnClickListener { click?.invoke(); close() }
                if (long != null) setOnLongClickListener { long(); close(); true }
            },
        )
    }
    row("← ABC", theme.specialText, null)
    action?.let { row(it.title, theme.specialText, it.onClick) }
    if (entries.isEmpty()) row(context.getString(R.string.empty), theme.keyText, null)
    entries.forEach { row(it.title, theme.keyText, it.onClick, it.onLongClick) }
    return ScrollView(context).apply {
        setBackgroundColor(Color.parseColor(theme.background))
        addView(list)
    }
}

/** While a word is being typed, its completions take the place of the profile row. */
internal fun suggestionKeys(words: List<String>): List<KeyConfig> =
    words.mapIndexed { i, word -> KeyConfig("w$i", word, KeyAction.AcceptSuggestion(word)) }

/** The AndroidX picker: categories, recently used and skin tones. It has no search. */
internal fun emojiView(context: Context, theme: KeyboardTheme, pick: (String) -> Unit, close: () -> Unit): View {
    val dark = Color.luminance(Color.parseColor(theme.background)) < 0.5f
    val themed = ContextThemeWrapper(
        context,
        if (dark) android.R.style.Theme_DeviceDefault else android.R.style.Theme_DeviceDefault_Light,
    )
    return LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.parseColor(theme.background))
        val padding = (8 * context.resources.displayMetrics.density).toInt()
        addView(
            TextView(context).apply {
                text = "← ABC"
                textSize = 16f
                setTextColor(Color.parseColor(theme.specialText))
                setPadding(padding * 2, padding, padding * 2, padding)
                setOnClickListener { close() }
            },
        )
        addView(
            EmojiPickerView(themed).apply { setOnEmojiPickedListener { pick(it.emoji) } },
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.MATCH_PARENT,
        )
    }
}
