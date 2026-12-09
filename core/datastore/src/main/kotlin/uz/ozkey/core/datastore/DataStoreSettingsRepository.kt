package uz.ozkey.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.SettingsRepository

class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<KeyboardSettings> = store.data
        // An unreadable file must not take the keyboard down: fall back to defaults.
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }
        .distinctUntilChanged()

    override suspend fun update(transform: (KeyboardSettings) -> KeyboardSettings) {
        store.edit { it.write(transform(it.toSettings()).sanitized()) }
    }
}

private object Keys {
    val activeProfile = longPreferencesKey("active_profile_id")
    val theme = stringPreferencesKey("theme_id")
    val widthLandscape = intPreferencesKey("width_landscape_percent")
    val spacing = intPreferencesKey("key_spacing_dp")
    val radius = intPreferencesKey("corner_radius_dp")
    val fontSize = intPreferencesKey("font_size_sp")
    val font = stringPreferencesKey("key_font")
    val opacity = intPreferencesKey("key_opacity_percent")
    val heightPortrait = intPreferencesKey("height_portrait_dp")
    val heightLandscape = intPreferencesKey("height_landscape_dp")
    val width = intPreferencesKey("width_percent")
    val developerMode = booleanPreferencesKey("developer_mode")
    val autocorrect = booleanPreferencesKey("autocorrect")
    val autoCapitalize = booleanPreferencesKey("auto_capitalize")
    val sound = booleanPreferencesKey("sound")
    val vibration = booleanPreferencesKey("vibration")
    val oneHand = stringPreferencesKey("one_hand_mode")
    val tabMode = stringPreferencesKey("tab_mode")
    val indentSize = intPreferencesKey("indent_size")
    val language = stringPreferencesKey("active_language")
    val specialLetters = stringPreferencesKey("special_letter_placement")
    val clipboardHistory = booleanPreferencesKey("clipboard_history")
    val swipe = booleanPreferencesKey("swipe_typing")
    val appProfiles = booleanPreferencesKey("app_profiles")
}

private fun Preferences.toSettings(): KeyboardSettings {
    val default = KeyboardSettings()
    return KeyboardSettings(
        activeProfileId = this[Keys.activeProfile],
        themeId = this[Keys.theme] ?: default.themeId,
        widthLandscapePercent = this[Keys.widthLandscape] ?: default.widthLandscapePercent,
        keySpacingDp = this[Keys.spacing] ?: default.keySpacingDp,
        cornerRadiusDp = this[Keys.radius] ?: default.cornerRadiusDp,
        fontSizeSp = this[Keys.fontSize] ?: default.fontSizeSp,
        keyFont = enumOr(this[Keys.font], default.keyFont),
        keyOpacityPercent = this[Keys.opacity] ?: default.keyOpacityPercent,
        heightPortraitDp = this[Keys.heightPortrait] ?: default.heightPortraitDp,
        heightLandscapeDp = this[Keys.heightLandscape] ?: default.heightLandscapeDp,
        widthPercent = this[Keys.width] ?: default.widthPercent,
        developerMode = this[Keys.developerMode] ?: default.developerMode,
        autocorrect = this[Keys.autocorrect] ?: default.autocorrect,
        autoCapitalize = this[Keys.autoCapitalize] ?: default.autoCapitalize,
        sound = this[Keys.sound] ?: default.sound,
        vibration = this[Keys.vibration] ?: default.vibration,
        oneHandMode = enumOr(this[Keys.oneHand], default.oneHandMode),
        tabMode = enumOr(this[Keys.tabMode], default.tabMode),
        indentSize = this[Keys.indentSize] ?: default.indentSize,
        activeLanguage = this[Keys.language] ?: default.activeLanguage,
        specialLetterPlacement = enumOr(this[Keys.specialLetters], default.specialLetterPlacement),
        clipboardHistory = this[Keys.clipboardHistory] ?: default.clipboardHistory,
        swipeTyping = this[Keys.swipe] ?: default.swipeTyping,
        appProfiles = this[Keys.appProfiles] ?: default.appProfiles,
    ).sanitized()
}

private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback

private fun MutablePreferences.write(value: KeyboardSettings) {
    putOrRemove(Keys.activeProfile, value.activeProfileId)
    this[Keys.theme] = value.themeId
    this[Keys.widthLandscape] = value.widthLandscapePercent
    this[Keys.spacing] = value.keySpacingDp
    this[Keys.radius] = value.cornerRadiusDp
    this[Keys.fontSize] = value.fontSizeSp
    this[Keys.font] = value.keyFont.name
    this[Keys.opacity] = value.keyOpacityPercent
    this[Keys.heightPortrait] = value.heightPortraitDp
    this[Keys.heightLandscape] = value.heightLandscapeDp
    this[Keys.width] = value.widthPercent
    this[Keys.developerMode] = value.developerMode
    this[Keys.autocorrect] = value.autocorrect
    this[Keys.autoCapitalize] = value.autoCapitalize
    this[Keys.sound] = value.sound
    this[Keys.vibration] = value.vibration
    this[Keys.oneHand] = value.oneHandMode.name
    this[Keys.tabMode] = value.tabMode.name
    this[Keys.indentSize] = value.indentSize
    this[Keys.language] = value.activeLanguage
    this[Keys.specialLetters] = value.specialLetterPlacement.name
    this[Keys.clipboardHistory] = value.clipboardHistory
    this[Keys.swipe] = value.swipeTyping
    this[Keys.appProfiles] = value.appProfiles
}

private fun <T> MutablePreferences.putOrRemove(key: Preferences.Key<T>, value: T?) {
    if (value == null) remove(key) else this[key] = value
}
