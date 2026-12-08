package uz.ozkey.data

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import uz.ozkey.core.database.ClipboardItemEntity
import uz.ozkey.core.database.OzkeyDatabase
import uz.ozkey.core.database.LayoutEntity
import uz.ozkey.core.database.KeyEntity
import uz.ozkey.core.database.ProfileEntity
import uz.ozkey.core.database.SnippetEntity
import uz.ozkey.core.model.ClipItem
import uz.ozkey.core.model.ClipboardRepository
import uz.ozkey.core.model.CodeSnippet
import uz.ozkey.core.model.Profile
import uz.ozkey.core.model.ProfileRepository
import uz.ozkey.core.model.SnippetRepository

class RoomSnippetRepository(
    private val database: OzkeyDatabase,
    private val builtin: List<CodeSnippet>,
) : SnippetRepository {
    private val dao = database.snippetDao()
    private val seeding = Mutex()

    private suspend fun seed() = seeding.withLock {
        if (dao.count() == 0) builtin.forEach { save(it) }
    }

    override fun search(query: String) = dao.search(query)
        // search("") matches every row, including an empty title or content.
        .onStart { seed() }
        .map { rows ->
            rows.map { CodeSnippet(it.id, it.title, it.content, it.language, it.category, it.trigger, it.favorite) }
        }

    override suspend fun save(snippet: CodeSnippet) {
        require(valid(snippet)) { "snippet" }
        dao.upsert(
            SnippetEntity(
                snippet.id, snippet.title, snippet.content, snippet.language, snippet.category,
                snippet.trigger?.takeIf { it.isNotBlank() }, snippet.favorite, System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun delete(id: Long) = dao.delete(id)

    override fun export(snippets: List<CodeSnippet>) = Json.encodeToString(snippets)

    override suspend fun import(text: String): Int {
        require(text.length <= 500_000) { "file too large" }
        val parsed = Json.decodeFromString<List<CodeSnippet>>(text)
        require(parsed.size <= 500 && parsed.all(::valid)) { "snippet" }
        // Imported ids are ignored so a file can never overwrite existing snippets.
        parsed.forEach { save(it.copy(id = 0)) }
        return parsed.size
    }

    private fun valid(s: CodeSnippet) = s.title.length in 1..80 && s.content.length in 1..10_000 &&
        s.language.length <= 20 && s.category.length <= 40 && (s.trigger?.length ?: 0) <= 30
}

class RoomProfileRepository(
    private val database: OzkeyDatabase,
    private val builtin: List<Profile>,
) : ProfileRepository {
    private val dao = database.profileDao()
    private val layouts = database.layoutDao()
    private val seeding = Mutex()
    private val layoutIds = mutableMapOf<Long, Long>()

    // A profile's quick keys are stored as a one-row layout of layer "PROFILE".
    override val profiles = dao.observeAll()
        .onStart { seeding.withLock { if (dao.count() == 0) builtin.forEach { create(it) } } }
        .map { rows ->
            rows.map { row ->
                layoutIds[row.id] = row.layoutId
                Profile(
                    row.id, row.name, row.kind, row.autoPairing,
                    layouts.keys(row.layoutId).map { it.label }, row.isBuiltin,
                )
            }
        }
        .distinctUntilChanged()

    override suspend fun create(profile: Profile) {
        require(profile.name.isNotBlank() && profile.quickKeys.size <= 12) { "profile" }
        val existing = profile.name.take(30)
        val layoutId = layouts.insertLayout(
            LayoutEntity(name = existing, languageTag = profile.language, layer = "PROFILE", schemaVersion = 1),
        )
        layouts.insertKeys(
            profile.quickKeys.mapIndexed { i, word ->
                KeyEntity(layoutId = layoutId, rowIndex = 0, position = i, label = word.take(30), actionJson = "")
            },
        )
        try {
            dao.insert(
                ProfileEntity(
                    name = existing, kind = profile.language, layoutId = layoutId,
                    autocorrectPolicy = "OFF", autoPairing = profile.autoPairing, isBuiltin = profile.builtin,
                ),
            )
        } catch (e: android.database.SQLException) {
            // Duplicate name.
            layouts.deleteLayout(layoutId)
        }
    }

    override suspend fun delete(profile: Profile) {
        val layoutId = layoutIds[profile.id]
        dao.delete(profile.id)
        layoutId?.let { layouts.deleteLayout(it) }
    }
}

class RoomClipboardRepository(private val database: OzkeyDatabase) : ClipboardRepository {
    private val dao = database.clipboardDao()

    override val items = dao.observeAll()
        .onStart { prune() }
        .map { rows -> rows.map { ClipItem(it.id, it.content, it.favorite) } }

    override suspend fun add(content: String) {
        if (content.isBlank() || content.length > 10_000) return
        dao.removeDuplicate(content)
        dao.insert(ClipboardItemEntity(content = content, createdAt = System.currentTimeMillis()))
        prune()
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    override suspend fun clear() = dao.clear()

    private suspend fun prune() = dao.prune(System.currentTimeMillis() - 24 * 60 * 60 * 1000L, 30)
}
