package com.english.app.data.library

import com.english.app.data.net.BinaryFetcher
import com.english.app.data.net.HttpBinaryFetcher
import com.english.app.data.shadowing.LrcLine
import com.english.app.data.shadowing.LrcParser
import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.MediaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface ArticleLoadResult {
    data class Content(
        val audio: MediaSource,
        val lines: List<String>,
        val lrcLines: List<LrcLine>,
    ) : ArticleLoadResult

    data class Empty(val reason: ArticleEmptyReason) : ArticleLoadResult
}

enum class ArticleEmptyReason { OFFLINE_NO_CACHE, NO_CONTENT }

sealed interface CacheOutcome {
    data object Success : CacheOutcome
    data class Failure(val failed: List<ContentPart>) : CacheOutcome
}

enum class ContentPart { TEXT, AUDIO, LRC }

/**
 * 文章详情数据仓库：优先使用本地缓存（LRC/TXT/MP3），缺失时拉取文本；
 * 正文优先级 LRC > TXT，都没有时按「未缓存且无网络」或「无正文」区分空态。
 */
class ArticleRepository(
    private val filesDir: File,
    private val fetcher: LibraryFetcher = HttpLibraryFetcher(),
    private val binaryFetcher: BinaryFetcher = HttpBinaryFetcher(),
) {

    suspend fun load(item: LibraryItem): ArticleLoadResult = withContext(Dispatchers.IO) {
        var lrcFetchFailed = false
        var txtFetchFailed = false

        val lrcLines = item.lrcUrl?.let { url ->
            val cached = readNonEmpty(CacheFiles.lrcFile(filesDir, url))
            val raw = when {
                cached != null -> cached
                else -> when (val fetched = fetcher.fetch(url)) {
                    is FetchResult.Success -> fetched.body.takeIf { it.isNotBlank() }
                    FetchResult.Failure -> null
                }.also { if (it == null) lrcFetchFailed = true }
            }
            raw?.let(LrcParser::parse).orEmpty()
        }.orEmpty()

        val txt = item.txtUrl?.let { url ->
            val cached = readNonEmpty(CacheFiles.textFile(filesDir, url))
            when {
                cached != null -> cached
                else -> when (val fetched = fetcher.fetch(url)) {
                    is FetchResult.Success -> fetched.body.takeIf { it.isNotBlank() }
                    FetchResult.Failure -> null
                }.also { if (it == null) txtFetchFailed = true }
            }
        }

        val lines = when {
            lrcLines.isNotEmpty() -> lrcLines.map { it.text }
            txt != null -> txtParagraphs(txt)
            else -> emptyList()
        }

        val audioFile = cachedAudio(item)
        if (lines.isEmpty()) {
            val reason = if ((lrcFetchFailed || txtFetchFailed) && audioFile == null) {
                ArticleEmptyReason.OFFLINE_NO_CACHE
            } else {
                ArticleEmptyReason.NO_CONTENT
            }
            return@withContext ArticleLoadResult.Empty(reason)
        }

        val audio = if (audioFile != null) {
            MediaSource.LocalFile(audioFile.path)
        } else {
            MediaSource.Remote(item.mp3Url)
        }
        ArticleLoadResult.Content(audio = audio, lines = lines, lrcLines = lrcLines)
    }

    fun cachedAudio(item: LibraryItem): File? {
        val file = CacheFiles.audioFile(filesDir, item.mp3Url)
        return file.takeIf { it.isFile && it.length() > 0L }
    }

    fun isFullyCached(item: LibraryItem): Boolean {
        if (cachedAudio(item) == null) return false
        if (item.lrcUrl != null && readNonEmpty(CacheFiles.lrcFile(filesDir, item.lrcUrl)) == null) {
            return false
        }
        if (item.txtUrl != null && readNonEmpty(CacheFiles.textFile(filesDir, item.txtUrl)) == null) {
            return false
        }
        return true
    }

    /** 缓存音频、文本与 LRC；已存在部分也会覆盖写。 */
    suspend fun cache(item: LibraryItem): CacheOutcome = withContext(Dispatchers.IO) {
        val failed = mutableListOf<ContentPart>()

        if (!binaryFetcher.download(item.mp3Url, CacheFiles.audioFile(filesDir, item.mp3Url))) {
            failed += ContentPart.AUDIO
        }

        item.txtUrl?.let { url ->
            val body = when (val fetched = fetcher.fetch(url)) {
                is FetchResult.Success -> fetched.body.takeIf { it.isNotBlank() }
                FetchResult.Failure -> null
            }
            if (body == null || !writeTextFile(CacheFiles.textFile(filesDir, url), body)) {
                failed += ContentPart.TEXT
            }
        }

        item.lrcUrl?.let { url ->
            val body = when (val fetched = fetcher.fetch(url)) {
                is FetchResult.Success -> fetched.body.takeIf { it.isNotBlank() }
                FetchResult.Failure -> null
            }
            if (body == null || !writeTextFile(CacheFiles.lrcFile(filesDir, url), body)) {
                failed += ContentPart.LRC
            }
        }

        if (failed.isEmpty()) CacheOutcome.Success else CacheOutcome.Failure(failed)
    }

    private fun writeTextFile(file: File, body: String): Boolean {
        return try {
            file.parentFile?.mkdirs()
            file.writeText(body)
            true
        } catch (e: IOException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

    private fun readNonEmpty(file: File): String? {
        if (!file.isFile || file.length() == 0L) return null
        return try {
            file.readText()
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    /** 按空行分段，段内换行合并为空格；丢弃疑似标题/日期的首段。 */
    private fun txtParagraphs(txt: String): List<String> {
        val paragraphs = txt.split(Regex("\\n\\s*\\n"))
            .map { it.replace(Regex("\\s*\\n\\s*"), " ").trim() }
            .filter { it.isNotEmpty() }
        if (paragraphs.size <= 1) return paragraphs
        val head = paragraphs[0]
        val looksLikeHeader = head.length < 80 && HEADER_ENDINGS.none { head.endsWith(it) }
        return if (looksLikeHeader) paragraphs.drop(1) else paragraphs
    }

    private companion object {
        val HEADER_ENDINGS = listOf(".", "?", "!", ":")
    }
}
