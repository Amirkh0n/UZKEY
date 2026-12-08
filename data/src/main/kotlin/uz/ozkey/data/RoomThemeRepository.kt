package uz.ozkey.data

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import uz.ozkey.core.database.ThemeDao
import uz.ozkey.core.database.ThemeEntity
import uz.ozkey.core.model.KeyboardTheme
import uz.ozkey.core.model.ThemeRepository

class RoomThemeRepository(private val dao: ThemeDao) : ThemeRepository {

    override val custom = dao.observe(KeyboardTheme.CUSTOM)
        .map { row -> row?.let { runCatching { Json.decodeFromString<KeyboardTheme>(it.colorsJson) }.getOrNull() } }
        .distinctUntilChanged()

    override suspend fun saveCustom(theme: KeyboardTheme) {
        require(theme.isValid) { "color" }
        // Shape and font are global settings; these columns are reserved for per-theme overrides.
        dao.upsert(
            ThemeEntity(
                id = dao.idOf(KeyboardTheme.CUSTOM) ?: 0,
                name = KeyboardTheme.CUSTOM,
                colorsJson = Json.encodeToString(theme),
                cornerRadius = 0,
                keySpacing = 0,
                fontFamily = "",
            ),
        )
    }
}
