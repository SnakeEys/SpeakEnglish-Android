package com.english.app.data.wordbook

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.SavedWord
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedWordStoreTest {

    private lateinit var database: LibraryDatabase
    private lateinit var store: SqliteSavedWordStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.deleteDatabase(LibraryDatabase.DATABASE_NAME)
        database = LibraryDatabase(context)
        store = SqliteSavedWordStore(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun word(name: String, created: Long = 100) = SavedWord(
        word = name,
        ipaGb = "gb",
        ipaUs = "us",
        meaning = "",
        sourceArticleId = "article",
        createdAtMs = created,
    )

    @Test
    fun insertIgnore_keepsFirstRecordOnDuplicate() {
        store.insertIgnore(word("hello"))
        store.insertIgnore(word("hello", created = 200).copy(ipaGb = "other"))

        val all = store.loadAll()
        assertEquals(1, all.size)
        assertEquals(100, all.single().createdAtMs)
        assertEquals("gb", all.single().ipaGb)
    }

    @Test
    fun delete_removesOnlyMatchingWord() {
        store.insertIgnore(word("hello"))
        store.insertIgnore(word("world"))

        store.delete("HELLO")

        assertEquals(listOf("world"), store.loadAll().map { it.word })
        assertFalse(store.loadAll().any { it.word == "hello" })
    }

    @Test
    fun updateMeaningIfEmpty_doesNotOverwriteExistingMeaning() {
        store.insertIgnore(word("hello"))
        store.insertIgnore(word("world").copy(meaning = "世界"))

        assertEquals(1, store.updateMeaningIfEmpty("hello", "你好"))
        assertEquals(0, store.updateMeaningIfEmpty("world", "覆盖"))
        assertEquals(0, store.updateMeaningIfEmpty("hello", "再次覆盖"))

        val all = store.loadAll().associateBy { it.word }
        assertEquals("你好", all.getValue("hello").meaning)
        assertEquals("世界", all.getValue("world").meaning)
    }

    @Test
    fun upsert_replacesRecord() {
        store.insertIgnore(word("hello"))
        store.upsert(word("hello", created = 50).copy(meaning = "较早的远端快照"))

        val single = store.loadAll().single()
        assertEquals(50, single.createdAtMs)
        assertEquals("较早的远端快照", single.meaning)
    }

    @Test
    fun clearAll_emptiesTable() {
        store.insertIgnore(word("hello"))
        store.insertIgnore(word("world"))

        store.clearAll()

        assertTrue(store.loadAll().isEmpty())
    }
}