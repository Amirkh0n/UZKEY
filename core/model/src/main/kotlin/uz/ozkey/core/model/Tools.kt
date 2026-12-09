package uz.ozkey.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
data class CodeSnippet(
    val id: Long = 0,
    val title: String,
    val content: String,
    val language: String,
    val category: String = "",
    val trigger: String? = null,
    val favorite: Boolean = false,
)

/** [language] selects which snippets the profile offers; [quickKeys] form its key row. */
@Serializable
data class Profile(
    val id: Long = 0,
    val name: String,
    val language: String,
    val autoPairing: Boolean,
    val quickKeys: List<String>,
    val builtin: Boolean = false,
)

data class ClipItem(val id: Long, val content: String, val favorite: Boolean)

interface SnippetRepository {
    fun search(query: String): Flow<List<CodeSnippet>>
    suspend fun save(snippet: CodeSnippet)
    suspend fun delete(id: Long)
    fun export(snippets: List<CodeSnippet>): String

    /** @return how many snippets were added. @throws IllegalArgumentException for a bad file. */
    suspend fun import(text: String): Int
}

interface ProfileRepository {
    val profiles: Flow<List<Profile>>
    suspend fun create(profile: Profile)
    suspend fun delete(profile: Profile)
}

interface ClipboardRepository {
    val items: Flow<List<ClipItem>>
    suspend fun add(content: String)
    suspend fun setFavorite(id: Long, favorite: Boolean)

    /** Removes everything, favorites included. */
    suspend fun clear()
}

data class PersonalWord(val id: Long, val word: String, val language: String, val frequency: Int)

interface DictionaryRepository {
    /** Words of a bundled language, most frequent first. */
    suspend fun words(language: String): List<String>
    fun personal(language: String): Flow<List<PersonalWord>>
    suspend fun learn(word: String, language: String)
    suspend fun delete(id: Long)
    suspend fun clear()

    companion object {
        val LANGUAGES = listOf("uz", "en", "ru")
    }
}

interface AppRuleRepository {
    /** Package name to profile id. */
    val rules: Flow<Map<String, Long>>

    /** A null [profileId] removes the rule. */
    suspend fun set(packageName: String, profileId: Long?)
}

/** Manual choice in this app wins, then the app's rule, then the globally selected profile. */
fun selectProfile(
    packageName: String?,
    rules: Map<String, Long>,
    automatic: Boolean,
    override: Pair<String?, Long?>?,
    global: Long?,
): Long? = when {
    override != null && override.first == packageName -> override.second
    automatic && packageName in rules -> rules[packageName]
    else -> global
}
