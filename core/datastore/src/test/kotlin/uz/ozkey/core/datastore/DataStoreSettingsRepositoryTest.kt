package uz.ozkey.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.OneHandMode
import uz.ozkey.core.model.TabMode

class DataStoreSettingsRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun store(file: File, scope: CoroutineScope) =
        PreferenceDataStoreFactory.create(scope = scope) { file }

    private fun withStore(file: File, block: suspend (DataStoreSettingsRepository) -> Unit) = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + Job())
        try {
            block(DataStoreSettingsRepository(store(file, scope)))
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
        }
    }

    private fun newFile() = File(folder.root, "test.preferences_pb")

    @Test
    fun `empty store returns defaults`() = withStore(newFile()) {
        assertEquals(KeyboardSettings(), it.settings.first())
    }

    @Test
    fun `changes survive reopening the file`() {
        val file = newFile()
        val changed = KeyboardSettings(
            activeProfileId = 7,
            developerMode = true,
            oneHandMode = OneHandMode.LEFT,
            tabMode = TabMode.INDENT,
        )
        withStore(file) { repository -> repository.update { changed } }
        withStore(file) { assertEquals(changed, it.settings.first()) }
    }

    @Test
    fun `out of range values are clamped`() = withStore(newFile()) { repository ->
        repository.update { it.copy(heightPortraitDp = 10, widthPercent = 500, indentSize = 0) }

        val saved = repository.settings.first()

        assertEquals(150, saved.heightPortraitDp)
        assertEquals(100, saved.widthPercent)
        assertEquals(1, saved.indentSize)
    }

    @Test
    fun `unknown enum value falls back to default`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val store = store(newFile(), scope)
        store.edit { it[stringPreferencesKey("tab_mode")] = "REMOVED_MODE" }

        assertEquals(TabMode.LITERAL, DataStoreSettingsRepository(store).settings.first().tabMode)
        scope.coroutineContext.job.cancelAndJoin()
    }
}
