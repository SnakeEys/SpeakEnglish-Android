package com.english.app.data.library

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.domain.model.LibraryItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LibraryItemStoreTest {

    private lateinit var database: LibraryDatabase
    private lateinit var store: LibraryItemStore
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        databaseFile = context.getDatabasePath(LibraryDatabase.DATABASE_NAME)
        context.deleteDatabase(LibraryDatabase.DATABASE_NAME)
        database = LibraryDatabase(context)
        store = LibraryItemStore(database)
    }

    @After
    fun tearDown() {
        database.close()
        databaseFile.parentFile?.let { dir -> databaseFile.delete(); dir.delete() }
    }

    @Test
    fun replaceAll_thenLoadAll_roundTripsCount() {
        store.replaceAll(listOf(item("a"), item("b"), item("c")), 1_000L)

        assertEquals(3, store.loadAll().size)
    }

    @Test
    fun replaceAll_sameId_overwritesFields() {
        store.replaceAll(listOf(item("a", title = "first")), 1_000L)
        store.replaceAll(listOf(item("a", title = "second")), 2_000L)

        val loaded = store.loadAll()
        assertEquals(1, loaded.size)
        assertEquals("second", loaded.single().title)
    }

    @Test
    fun replaceAll_nullOptionalUrls_roundTripAsNull() {
        store.replaceAll(
            listOf(item("a").copy(txtUrl = null, lrcUrl = null)),
            1_000L,
        )

        val loaded = store.loadAll().single()
        assertNull(loaded.txtUrl)
        assertNull(loaded.lrcUrl)
    }

    @Test
    fun loadAll_ordersByDateDescThenIdAsc() {
        store.replaceAll(
            listOf(
                item("b", date = "2025-03-18"),
                item("a", date = "2025-03-18"),
                item("c", date = "2025-03-19"),
            ),
            1_000L,
        )

        assertEquals(listOf("c", "a", "b"), store.loadAll().map { it.id })
    }

    private fun item(id: String, title: String = "title-$id", date: String = "2025-03-18") =
        LibraryItem(
            id = id,
            title = title,
            date = date,
            category = "Health-and-Lifestyle",
            categoryCn = "健康生活",
            sourcePage = "1",
            mp3Url = "https://example.com/$id.mp3",
            txtUrl = "https://example.com/$id.txt",
            lrcUrl = "https://example.com/$id.lrc",
        )
}
