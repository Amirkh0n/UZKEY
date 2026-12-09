package uz.ozkey.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import uz.ozkey.core.database.UserWordDao
import uz.ozkey.core.model.DictionaryRepository
import uz.ozkey.core.model.PersonalWord

class RoomDictionaryRepository(
    private val dao: UserWordDao,
    private val bundled: (String) -> String,
) : DictionaryRepository {

    override suspend fun words(language: String): List<String> = withContext(Dispatchers.IO) {
        if (language !in DictionaryRepository.LANGUAGES) emptyList() else bundled(language).lines().filter { it.isNotBlank() }
    }

    override fun personal(language: String) = dao.observe(language)
        .map { rows -> rows.map { PersonalWord(it.id, it.word, it.languageTag, it.frequency) } }

    override suspend fun learn(word: String, language: String) =
        dao.learn(word, word.lowercase(), language, System.currentTimeMillis())

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun clear() = dao.clear()
}
