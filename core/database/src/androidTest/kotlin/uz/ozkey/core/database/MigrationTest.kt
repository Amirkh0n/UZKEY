package uz.ozkey.core.database

import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @Test
    fun version1DataSurvivesMigration() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        context.deleteDatabase("migration.db")
        val schema = JSONObject(
            instrumentation.context.assets.open("${OzkeyDatabase::class.java.name}/1.json")
                .bufferedReader().use { it.readText() },
        ).getJSONObject("database")

        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath("migration.db").apply { parentFile?.mkdirs() }, null)
            .use { db ->
                val entities = schema.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    val table = entity.getString("tableName")
                    fun run(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
                    run(entity.getString("createSql"))
                    val indices = entity.optJSONArray("indices") ?: continue
                    for (j in 0 until indices.length()) run(indices.getJSONObject(j).getString("createSql"))
                }
                val setup = schema.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
                db.execSQL("INSERT INTO keyboard_layouts VALUES (1, 'old', 'uz', 'LETTERS', 1, 0)")
                db.execSQL("INSERT INTO key_configurations VALUES (1, 1, 0, 0, 'ö', '{}', NULL, 1.0, 1)")
                db.version = 1
            }

        val migrated = Room.databaseBuilder<OzkeyDatabase>(context, "migration.db")
            .setDriver(AndroidSQLiteDriver())
            .build()
        try {
            val key = migrated.layoutDao().keys(1).single()
            assertEquals("ö", key.label)
            assertEquals(1f, key.rowHeight, 0f)
        } finally {
            migrated.close()
        }
    }
}
