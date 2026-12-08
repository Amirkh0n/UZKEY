package uz.ozkey.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OzkeyDatabaseTest {

    private lateinit var db: OzkeyDatabase

    @Before
    fun open() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder<OzkeyDatabase>(context)
            .setDriver(AndroidSQLiteDriver())
            .build()
    }

    @After
    fun close() = db.close()

    private fun snippet(title: String, content: String, favorite: Boolean = false) = SnippetEntity(
        title = title, content = content, language = "python", category = "test",
        favorite = favorite, updatedAt = 0,
    )

    @Test
    fun deletingALayoutDeletesItsKeys() = runBlocking {
        val dao = db.layoutDao()
        val id = dao.insertLayout(LayoutEntity(name = "t", languageTag = "uz", layer = "LETTERS", schemaVersion = 1))
        dao.insertKeys(listOf(KeyEntity(layoutId = id, rowIndex = 0, position = 0, label = "ö", actionJson = "{}")))
        assertEquals("ö", dao.keys(id).single().label)

        dao.deleteLayout(id)

        assertTrue(dao.keys(id).isEmpty())
    }

    @Test
    fun searchIsLiteralAndPutsFavoritesFirst() = runBlocking {
        val dao = db.snippetDao()
        dao.upsert(snippet("a percent", "print('%s')"))
        dao.upsert(snippet("b favorite", "x % y", favorite = true))
        dao.upsert(snippet("c other", "pass"))

        assertEquals(listOf("b favorite", "a percent"), dao.search("%").first().map { it.title })
    }
}
