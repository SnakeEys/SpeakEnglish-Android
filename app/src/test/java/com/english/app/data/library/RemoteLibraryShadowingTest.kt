package com.english.app.data.library

import com.english.app.data.shadowing.ShadowingLoadError
import com.english.app.data.shadowing.ShadowingLoadResult
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ShadowingSegment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class RemoteLibraryShadowingTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun loadShadowing_threeLrcLines_buildsSegments() = runBlocking {
        val fetcher = libraryFetcher().also { it.put(LRC_URL, LRC_BODY) }

        val segments = success(repository(fetcher).loadShadowing(ITEM_ID))

        assertEquals(3, segments.size)
        assertEquals(listOf("lrc_0", "lrc_1", "lrc_2"), segments.map { it.id })
        assertEquals(listOf("Good morning", "How are you", "I am fine"), segments.map { it.text })
        assertEquals(listOf(0L, 1000L, 2500L), segments.map { it.startMs })
        assertEquals(listOf(1000L, 2500L, null), segments.map { it.endMs })
        assertEquals(MediaSource.Remote(MP3_URL), segments.first().audio)
    }

    @Test
    fun loadShadowing_secondCall_reusesLrcCache() = runBlocking {
        val fetcher = libraryFetcher().also { it.put(LRC_URL, LRC_BODY) }
        val repository = repository(fetcher)

        repository.loadShadowing(ITEM_ID)
        success(repository.loadShadowing(ITEM_ID))

        assertEquals(1, fetcher.calls.count { it == LRC_URL })
        assertTrue(lrcCacheFile().exists())
        assertEquals(LRC_BODY, lrcCacheFile().readText())
    }

    @Test
    fun loadShadowing_missingLrcUrl_returnsLrcMissing() = runBlocking {
        val result = repository(libraryFetcher(lrcUrl = null)).loadShadowing(ITEM_ID)

        assertEquals(ShadowingLoadResult.Failure(ShadowingLoadError.LRC_MISSING), result)
    }

    @Test
    fun loadShadowing_lrcFetchFailure_returnsLrcUnavailable() = runBlocking {
        val result = repository(libraryFetcher()).loadShadowing(ITEM_ID)

        assertEquals(ShadowingLoadResult.Failure(ShadowingLoadError.LRC_UNAVAILABLE), result)
    }

    @Test
    fun loadShadowing_unknownItem_returnsItemUnavailable() = runBlocking {
        val result = repository(libraryFetcher()).loadShadowing("missing-item")

        assertEquals(ShadowingLoadResult.Failure(ShadowingLoadError.ITEM_UNAVAILABLE), result)
    }

    @Test
    fun loadShadowing_lrcWithoutTextLines_returnsNoSegmentsAndDeletesCache() = runBlocking {
        val fetcher = libraryFetcher().also { it.put(LRC_URL, "[ar:Someone]\n[ti:Title]") }

        val result = repository(fetcher).loadShadowing(ITEM_ID)

        assertEquals(ShadowingLoadResult.Failure(ShadowingLoadError.NO_SEGMENTS), result)
        assertFalse(lrcCacheFile().exists())
    }

    @Test
    fun loadShadowing_lrcCacheFilename_isSha256OfOriginalUrl() = runBlocking {
        val fetcher = libraryFetcher().also { it.put(LRC_URL, LRC_BODY) }

        repository(fetcher).loadShadowing(ITEM_ID)

        assertEquals(sha256Hex(LRC_URL) + ".lrc", lrcCacheFile().name)
    }

    private fun repository(fetcher: LibraryFetcher): RemoteLibraryRepository {
        return RemoteLibraryRepository(tempFolder.root, fetcher)
    }

    private fun lrcCacheFile(): File {
        return File(File(tempFolder.root, "lrc"), sha256Hex(LRC_URL) + ".lrc")
    }

    private fun libraryFetcher(lrcUrl: String? = LRC_URL): FakeFetcher {
        return FakeFetcher().also {
            it.put(RemoteLibraryRepository.LIBRARY_URL, itemLibrary(lrcUrl))
        }
    }

    private fun itemLibrary(lrcUrl: String?): String {
        val lrcJson = lrcUrl?.let { "\"$it\"" } ?: "null"
        return """{"updated_at":"2026-11-14T22:57:25+00:00","count":1,
            "categories":[{"name":"科学技术","count":1}],
            "items":[{"id":"$ITEM_ID","title":"Title","date":"2026-11-14",
            "category":"Science-and-Technology","category_cn":"科学技术",
            "source_page":"https://example.com/1","mp3_url":"$MP3_URL",
            "txt_url":"https://cdn.example.com/1.txt","lrc_url":$lrcJson}]}"""
    }

    private fun success(result: ShadowingLoadResult): List<ShadowingSegment> {
        assertTrue("expected Success but was $result", result is ShadowingLoadResult.Success)
        return (result as ShadowingLoadResult.Success).segments
    }

    private class FakeFetcher : LibraryFetcher {
        val calls = mutableListOf<String>()
        val responses = mutableMapOf<String, FetchResult>()

        fun put(url: String, body: String) {
            responses[url] = FetchResult.Success(body)
        }

        override suspend fun fetch(url: String): FetchResult {
            calls += url
            return responses[url] ?: FetchResult.Failure
        }
    }

    private companion object {
        const val ITEM_ID = "item-1"
        const val MP3_URL = "https://cdn.example.com/1.mp3"
        const val LRC_URL = "https://cdn.example.com/1.lrc"
        const val LRC_BODY = "[00:00.00]Good morning\n[00:01.00]How are you\n[00:02.50]I am fine"

        fun sha256Hex(value: String): String {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
