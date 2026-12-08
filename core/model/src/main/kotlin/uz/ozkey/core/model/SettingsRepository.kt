package uz.ozkey.core.model

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<KeyboardSettings>

    /** Atomically changes the settings. Out-of-range values are clamped. */
    suspend fun update(transform: (KeyboardSettings) -> KeyboardSettings)
}
