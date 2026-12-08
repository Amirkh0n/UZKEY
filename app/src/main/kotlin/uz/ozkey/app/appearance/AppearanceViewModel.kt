package uz.ozkey.app.appearance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.KeyboardTheme
import uz.ozkey.core.model.LayoutRepository
import uz.ozkey.core.model.SettingsRepository
import uz.ozkey.core.model.ThemeRepository

data class AppearanceState(val settings: KeyboardSettings, val custom: KeyboardTheme?)

@HiltViewModel
class AppearanceViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val themes: ThemeRepository,
    layouts: LayoutRepository,
) : ViewModel() {

    val previewLayouts = layouts.builtin

    /** Null until the stored values are read, so controls never show or save defaults by mistake. */
    val state = combine(settings.settings, themes.custom, ::AppearanceState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(change: (KeyboardSettings) -> KeyboardSettings) {
        viewModelScope.launch { settings.update(change) }
    }

    fun saveColors(theme: KeyboardTheme) {
        viewModelScope.launch { themes.saveCustom(theme) }
    }
}
