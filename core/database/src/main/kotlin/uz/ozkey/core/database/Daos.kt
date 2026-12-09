package uz.ozkey.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

// DAOs for the remaining tables are added together with the features that use them.

@Dao
interface LayoutDao {
    @Insert
    suspend fun insertLayout(layout: LayoutEntity): Long

    @Insert
    suspend fun insertKeys(keys: List<KeyEntity>)

    @Query("SELECT * FROM key_configurations WHERE layout_id = :layoutId ORDER BY row_index, position")
    suspend fun keys(layoutId: Long): List<KeyEntity>

    @Query("DELETE FROM keyboard_layouts WHERE id = :id")
    suspend fun deleteLayout(id: Long)

    @Query("SELECT * FROM keyboard_layouts WHERE is_builtin = 0")
    fun observeCustomLayouts(): Flow<List<LayoutEntity>>

    @Query("SELECT * FROM key_configurations ORDER BY layout_id, row_index, position")
    fun observeKeys(): Flow<List<KeyEntity>>

    @Query("DELETE FROM keyboard_layouts WHERE layer = :layer AND is_builtin = 0")
    suspend fun deleteLayer(layer: String)

    /** Keeps one custom layout per layer. */
    @Transaction
    suspend fun replaceLayer(layout: LayoutEntity, keys: List<KeyEntity>) {
        deleteLayer(layout.layer)
        val id = insertLayout(layout)
        insertKeys(keys.map { it.copy(layoutId = id) })
    }
}

@Dao
interface ThemeDao {
    @Upsert
    suspend fun upsert(theme: ThemeEntity)

    @Query("SELECT * FROM themes WHERE name = :name")
    fun observe(name: String): Flow<ThemeEntity?>

    @Query("SELECT id FROM themes WHERE name = :name")
    suspend fun idOf(name: String): Long?
}

@Dao
interface ProfileDao {
    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Query("SELECT * FROM keyboard_profiles ORDER BY id")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT COUNT(*) FROM keyboard_profiles")
    suspend fun count(): Int

    @Query("DELETE FROM keyboard_profiles WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SnippetDao {
    /** Returns the new row id, or -1 when an existing snippet was updated. */
    @Upsert
    suspend fun upsert(snippet: SnippetEntity): Long

    // instr() treats the query literally, so "%" and "_" in code search work.
    @Query(
        "SELECT * FROM snippets WHERE instr(lower(title), lower(:query)) > 0 " +
            "OR instr(lower(content), lower(:query)) > 0 ORDER BY favorite DESC, title",
    )
    fun search(query: String): Flow<List<SnippetEntity>>

    @Query("SELECT COUNT(*) FROM snippets")
    suspend fun count(): Int

    @Query("DELETE FROM snippets WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_items ORDER BY favorite DESC, created_at DESC")
    fun observeAll(): Flow<List<ClipboardItemEntity>>

    @Insert
    suspend fun insert(item: ClipboardItemEntity)

    @Query("DELETE FROM clipboard_items WHERE content = :content AND favorite = 0")
    suspend fun removeDuplicate(content: String)

    @Query("UPDATE clipboard_items SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    /** Drops non-favorites that are too old or beyond the newest [keep]. */
    @Query(
        "DELETE FROM clipboard_items WHERE favorite = 0 AND (created_at < :oldest OR id NOT IN " +
            "(SELECT id FROM clipboard_items WHERE favorite = 0 ORDER BY created_at DESC LIMIT :keep))",
    )
    suspend fun prune(oldest: Long, keep: Int)

    @Query("DELETE FROM clipboard_items")
    suspend fun clear()
}

@Dao
interface UserWordDao {
    @Query("SELECT * FROM user_dictionary WHERE language_tag = :language ORDER BY frequency DESC, word LIMIT 2000")
    fun observe(language: String): Flow<List<UserWordEntity>>

    @Query(
        "UPDATE user_dictionary SET frequency = frequency + 1, updated_at = :now " +
            "WHERE normalized = :normalized AND language_tag = :language",
    )
    suspend fun bump(normalized: String, language: String, now: Long): Int

    @Insert
    suspend fun insert(word: UserWordEntity)

    @Transaction
    suspend fun learn(word: String, normalized: String, language: String, now: Long) {
        if (bump(normalized, language, now) == 0) {
            insert(UserWordEntity(word = word, normalized = normalized, languageTag = language, frequency = 1, updatedAt = now))
        }
    }

    @Query("DELETE FROM user_dictionary WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM user_dictionary")
    suspend fun clear()
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_profile_rules WHERE enabled = 1")
    fun observe(): Flow<List<AppProfileRuleEntity>>

    @Upsert
    suspend fun upsert(rule: AppProfileRuleEntity)

    @Query("DELETE FROM app_profile_rules WHERE package_name = :packageName")
    suspend fun delete(packageName: String)
}
