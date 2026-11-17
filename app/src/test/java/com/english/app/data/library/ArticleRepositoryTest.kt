package com.english.app.data.library

import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.MediaSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ArticleRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val item = LibraryItem(
        id = "item-1",
        title = "2025-03-18 [Health] Sample Article",
        date = "2025-03-18",
        category = "Health-and-Lifestyle",
        categoryCn = "健康生活",
        sourcePage = "1",
        mp3Url = MP3_URL,
        txtUrl = TXT_URL,
        lrcUrl = LRC_URL,
    )

    @Test
    fun load_cachedLrc_skipsLrcFetch() = runBlocking {
        writeCacheFile(CacheFiles.lrcFile(tempFolder.root, LRC_URL), LRC_BODY)
        val fetcher = FakeFetcher()
        val repository = ArticleRepository(tempFolder.root, fetcher)

        val result = repository.load(item)

        val content = content(result)
        assertEquals(listOf("Hello there", "Second line"), content.lines)
        assertFalse(fetcher.calls.contains(LRC_URL))
    }

    @Test
    fun load_withoutLrc_usesTxtParagraphsAndDropsHeader() = runBlocking {
        val fetcher = FakeFetcher().apply {
            put(TXT_URL, "Sample Article\n2025-03-18\n\nFirst sentence.\n\nSecond sentence.")
        }
        val repository = ArticleRepository(tempFolder.root, fetcher)

        val content = content(repository.load(item))

        assertEquals(listOf("First sentence.", "Second sentence."), content.lines)
        assertTrue(content.lrcLines.isEmpty())
    }

    @Test
    fun load_bothTextSourcesFailWithoutCachedAudio_returnsOfflineEmpty() = runBlocking {
        val repository = ArticleRepository(tempFolder.root, FakeFetcher())

        val result = repository.load(item)

        assertTrue(result is ArticleLoadResult.Empty)
        assertEquals(ArticleEmptyReason.OFFLINE_NO_CACHE, (result as ArticleLoadResult.Empty).reason)
    }

    @Test
    fun load_cachedAudio_returnsLocalFileSource() = runBlocking {
        val audioFile = CacheFiles.audioFile(tempFolder.root, MP3_URL)
        audioFile.parentFile?.mkdirs()
        audioFile.writeText("fake-mp3")
        val fetcher = FakeFetcher().apply { put(LRC_URL, LRC_BODY) }
        val repository = ArticleRepository(tempFolder.root, fetcher)

        val content = content(repository.load(item))

        assertEquals(MediaSource.LocalFile(audioFile.path), content.audio)
    }

    @Test
    fun isFullyCached_missingOptionalSourcesAreIgnored() = runBlocking {
        val audioFile = CacheFiles.audioFile(tempFolder.root, MP3_URL)
        audioFile.parentFile?.mkdirs()
        audioFile.writeText("fake-mp3")
        val repository = ArticleRepository(tempFolder.root, FakeFetcher())
        val withoutOptional = item.copy(txtUrl = null, lrcUrl = null)

        assertTrue(repository.isFullyCached(withoutOptional))
        assertFalse(repository.isFullyCached(item))
    }

    private fun writeCacheFile(file: File, body: String) {
        file.parentFile?.mkdirs()
        file.writeText(body)
    }

    private fun content(result: ArticleLoadResult): ArticleLoadResult.Content {
        assertTrue("expected Content but was $result", result is ArticleLoadResult.Content)
        return result as ArticleLoadResult.Content
    }

    private class FakeFetcher : LibraryFetcher {
        val calls = mutableListOf<String>()
        private val responses = mutableMapOf<String, FetchResult>()

        fun put(url: String, body: String) {
            responses[url] = FetchResult.Success(body)
        }

        override suspend fun fetch(url: String): FetchResult {
            calls += url
            return responses[url] ?: FetchResult.Failure
        }
    }

    private companion object {
        const val MP3_URL = "https://example.com/audio/2025-03-18/sample.mp3"
        const val TXT_URL = "https://example.com/text/2025-03-18/sample.txt"
        const val LRC_URL = "https://example.com/text/2025-03-18/sample.lrc"
        const val LRC_BODY = "[00:00.00]Hello there\n[00:02.00]Second line"
    }
}
