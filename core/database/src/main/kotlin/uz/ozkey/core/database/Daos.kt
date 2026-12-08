package uz.ozkey.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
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
}

@Dao
interface ProfileDao {
    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Query("SELECT * FROM keyboard_profiles ORDER BY name")
    fun observeAll(): Flow<List<ProfileEntity>>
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

    @Query("DELETE FROM snippets WHERE id = :id")
    suspend fun delete(id: Long)
}
