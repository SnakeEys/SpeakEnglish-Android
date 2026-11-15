package com.english.app.data.library

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RemoteLibraryRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun loadLibrary_firstFetch_writesCacheAndReportsFresh() = runBlocking {
        val fetcher = FakeFetcher().apply { putNews(VERSION_A, 1) }
        val repository = repository(fetcher)

        val result = repository.loadLibrary()

        val success = success(result)
        assertFalse(success.stale)
        assertEquals(1, success.snapshot.items.size)
        assertEquals(VERSION_A, cacheFile().readText().let { body ->
            (LibraryJsonParser.parse(body) as LibraryParseResult.Success).snapshot.updatedAt
        })
    }

    @Test
    fun loadLibrary_unchangedVersion_doesNotRewriteCache() = runBlocking {
        val fetcher = FakeFetcher().apply { putNews(VERSION_A, 1) }
        val repository = repository(fetcher)
        repository.loadLibrary()

        cacheFile().appendText("\n")
        val result = repository.loadLibrary()

        assertFalse(success(result).stale)
        assertTrue(cacheFile().readText().endsWith("\n"))
        assertEquals(2, fetcher.calls.size)
    }

    @Test
    fun loadLibrary_changedVersion_replacesCache() = runBlocking {
        val fetcher = FakeFetcher()
        fetcher.putNews(VERSION_A, 1)
        val repository = repository(fetcher)
        repository.loadLibrary()

        fetcher.putNews(VERSION_B, 1)
        val result = repository.loadLibrary()

        assertEquals(VERSION_B, success(result).snapshot.updatedAt)
        assertTrue(cacheFile().readText().contains(VERSION_B))
    }

    @Test
    fun loadLibrary_fetchFailureWithCache_returnsStaleCache() = runBlocking {
        val seedFetcher = FakeFetcher().apply { putNews(VERSION_A, 2) }
        repository(seedFetcher).loadLibrary()

        val result = repository(FakeFetcher()).loadLibrary()

        val success = success(result)
        assertTrue(success.stale)
        assertEquals(2, success.snapshot.items.size)
    }

    @Test
    fun loadLibrary_fetchFailureWithoutCache_returnsNetworkError() = runBlocking {
        val result = repository(FakeFetcher()).loadLibrary()

        assertEquals(LibraryResult.Failure(LibraryError.NETWORK), result)
    }

    @Test
    fun loadLibrary_corruptedCacheAndSuccessfulFetch_rewritesCache() = runBlocking {
        cacheDir().mkdirs()
        cacheFile().writeText("not json")
        val fetcher = FakeFetcher().apply { putNews(VERSION_A, 1) }
        val repository = repository(fetcher)

        val result = repository.loadLibrary()

        assertFalse(success(result).stale)
        val cachedSnapshot = (LibraryJsonParser.parse(cacheFile().readText()) as
            LibraryParseResult.Success).snapshot
        assertEquals(1, cachedSnapshot.items.size)
    }

    @Test
    fun loadLibrary_remoteMalformedWithCache_returnsStaleCache() = runBlocking {
        val seedFetcher = FakeFetcher().apply { putNews(VERSION_A, 1) }
        repository(seedFetcher).loadLibrary()

        val brokenFetcher = FakeFetcher()
        brokenFetcher.responses[RemoteLibraryRepository.LIBRARY_URL] =
            FetchResult.Success("not json")
        val result = repository(brokenFetcher).loadLibrary()

        val success = success(result)
        assertTrue(success.stale)
        assertEquals(VERSION_A, success.snapshot.updatedAt)
    }

    @Test
    fun loadLibrary_countMismatchWithSameVersion_rewritesCache() = runBlocking {
        val fetcher = FakeFetcher().apply { putNews(VERSION_A, 1) }
        val repository = repository(fetcher)
        repository.loadLibrary()

        cacheFile().appendText("\nMARKER")
        fetcher.put(
            RemoteLibraryRepository.LIBRARY_URL,
            libraryJson(VERSION_A, count = 3, itemCount = 1),
        )
        repository.loadLibrary()

        assertFalse(cacheFile().readText().contains("MARKER"))
    }

    @Test
    fun loadLibrary_libraryPathOccupiedByFile_returnsNetworkResult() = runBlocking {
        cacheDir().writeText("occupied")
        val fetcher = FakeFetcher().apply { putNews(VERSION_A, 1) }
        val result = repository(fetcher).loadLibrary()

        assertEquals(1, success(result).snapshot.items.size)
    }

    private fun repository(fetcher: LibraryFetcher): RemoteLibraryRepository {
        return RemoteLibraryRepository(tempFolder.root, fetcher)
    }

    private fun cacheDir(): File = File(tempFolder.root, "library")

    private fun cacheFile(): File = File(cacheDir(), "library.json")

    private fun success(result: LibraryResult): LibraryResult.Success {
        assertTrue("expected Success but was $result", result is LibraryResult.Success)
        return result as LibraryResult.Success
    }

    private class FakeFetcher : LibraryFetcher {
        val calls = mutableListOf<String>()
        val responses = mutableMapOf<String, FetchResult>()

        fun put(url: String, body: String) {
            responses[url] = FetchResult.Success(body)
        }

        fun putNews(updatedAt: String, itemCount: Int) {
            put(
                RemoteLibraryRepository.LIBRARY_URL,
                libraryJson(updatedAt, count = itemCount, itemCount = itemCount),
            )
        }

        override suspend fun fetch(url: String): FetchResult {
            calls += url
            return responses[url] ?: FetchResult.Failure
        }
    }

    private companion object {
        const val VERSION_A = "2026-11-13T10:00:00+00:00"
        const val VERSION_B = "2026-11-14T22:57:25+00:00"
    }
}

internal fun libraryJson(updatedAt: String, count: Int, itemCount: Int): String {
    val items = (1..itemCount).joinToString(",") { index ->
        """{"id":"item-$index","title":"Title $index","date":"2026-11-14",
        "category":"Science-and-Technology","category_cn":"科学技术",
        "source_page":"https://example.com/$index",
        "mp3_url":"https://cdn.example.com/$index.mp3",
        "txt_url":"https://cdn.example.com/$index.txt",
        "lrc_url":"https://cdn.example.com/$index.lrc"}"""
    }
    return """{"updated_at":"$updatedAt","count":$count,
        "categories":[{"name":"科学技术","count":$itemCount}],"items":[$items]}"""
}
