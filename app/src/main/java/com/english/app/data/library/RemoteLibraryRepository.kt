package com.english.app.data.library

import com.english.app.data.shadowing.LrcParser
import com.english.app.data.shadowing.ShadowingLoadError
import com.english.app.data.shadowing.ShadowingLoadResult
import com.english.app.data.shadowing.ShadowingSegmentResolver
import com.english.app.domain.model.LibraryDiagnostic
import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.LibrarySnapshot
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ShadowingContent
import com.english.app.domain.model.ShadowingSentence
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

sealed interface LibraryResult {
    data class Success(val snapshot: LibrarySnapshot, val stale: Boolean) : LibraryResult
    data class Failure(val error: LibraryError) : LibraryResult
}

enum class LibraryError { NETWORK, MALFORMED }

/**
 * 远程内容库仓库：每次请求 library.json 对比版本，版本未变时不重写缓存；
 * 网络失败时回退到磁盘缓存并标记 stale。
 */
class RemoteLibraryRepository(
    private val filesDir: File,
    private val fetcher: LibraryFetcher = HttpLibraryFetcher(),
) {
    private val mutex = Mutex()
    private var memorySnapshot: LibrarySnapshot? = null

    private val libraryDir: File get() = File(filesDir, "library")
    private val libraryCache: File get() = File(libraryDir, "library.json")

    suspend fun loadLibrary(): LibraryResult = mutex.withLock {
        val cached = memorySnapshot ?: readCache()?.let { raw ->
            (LibraryJsonParser.parse(raw) as? LibraryParseResult.Success)?.snapshot
        }
        when (val fetched = fetcher.fetch(LIBRARY_URL)) {
            FetchResult.Failure -> {
                if (cached != null) {
                    LibraryResult.Success(cached, stale = true)
                } else {
                    LibraryResult.Failure(LibraryError.NETWORK)
                }
            }
            is FetchResult.Success -> {
                when (val parsed = LibraryJsonParser.parse(fetched.body)) {
                    LibraryParseResult.Malformed -> {
                        if (cached != null) {
                            LibraryResult.Success(cached, stale = true)
                        } else {
                            LibraryResult.Failure(LibraryError.MALFORMED)
                        }
                    }
                    is LibraryParseResult.Success -> {
                        val remote = parsed.snapshot
                        val unchanged = cached != null &&
                            cached.updatedAt == remote.updatedAt &&
                            cached.count == remote.count &&
                            LibraryDiagnostic.COUNT_MISMATCH !in remote.diagnostics
                        if (unchanged && cached != null) {
                            LibraryResult.Success(cached, stale = false)
                        } else {
                            writeCache(fetched.body)
                            memorySnapshot = remote
                            LibraryResult.Success(remote, stale = false)
                        }
                    }
                }
            }
        }
    }

    /** 只读本地快照（内存或磁盘），不发起网络请求、不抛错。 */
    suspend fun readCachedSnapshot(): LibrarySnapshot? = mutex.withLock {
        memorySnapshot ?: readCache()?.let { raw ->
            (LibraryJsonParser.parse(raw) as? LibraryParseResult.Success)?.snapshot
        }
    }

    /** 只读本地快照查找条目，不触发网络请求。 */
    suspend fun findCachedItem(itemId: String): LibraryItem? =
        readCachedSnapshot()?.items?.firstOrNull { it.id == itemId }

    suspend fun loadShadowing(itemId: String): ShadowingLoadResult {
        val snapshot = when (val result = loadLibrary()) {
            is LibraryResult.Failure -> return ShadowingLoadResult.Failure(
                when (result.error) {
                    LibraryError.NETWORK -> ShadowingLoadError.LRC_UNAVAILABLE
                    LibraryError.MALFORMED -> ShadowingLoadError.ITEM_UNAVAILABLE
                },
            )
            is LibraryResult.Success -> result.snapshot
        }
        val item = snapshot.items.firstOrNull { it.id == itemId }
            ?: return ShadowingLoadResult.Failure(ShadowingLoadError.ITEM_UNAVAILABLE)
        val lrcUrl = item.lrcUrl
            ?: return ShadowingLoadResult.Failure(ShadowingLoadError.LRC_MISSING)

        val raw = readLrcCache(lrcUrl) ?: when (val fetched = fetcher.fetch(lrcUrl)) {
            FetchResult.Failure -> return ShadowingLoadResult.Failure(
                ShadowingLoadError.LRC_UNAVAILABLE,
            )
            is FetchResult.Success -> {
                if (fetched.body.isBlank()) {
                    return ShadowingLoadResult.Failure(ShadowingLoadError.LRC_UNAVAILABLE)
                }
                writeLrcCache(lrcUrl, fetched.body)
                fetched.body
            }
        }

        val lines = LrcParser.parse(raw)
        if (lines.isEmpty()) {
            deleteLrcCache(lrcUrl)
            return ShadowingLoadResult.Failure(ShadowingLoadError.NO_SEGMENTS)
        }

        val cachedAudio = CacheFiles.audioFile(filesDir, item.mp3Url)
            .takeIf { it.isFile && it.length() > 0L }
        val audio = if (cachedAudio != null) {
            MediaSource.LocalFile(cachedAudio.path)
        } else {
            MediaSource.Remote(item.mp3Url)
        }
        val sentences = lines.mapIndexed { index, line ->
            ShadowingSentence(
                id = "lrc_$index",
                text = line.text,
                audio = audio,
                startMs = line.startMs,
                endMs = lines.getOrNull(index + 1)?.startMs,
            )
        }
        return ShadowingSegmentResolver.resolve(
            block = ShadowingContent(audio = audio, lrcAssetPath = null, sentences = sentences),
            lrcLines = emptyList(),
        )
    }

    private fun readCache(): String? {
        val file = libraryCache
        if (!file.isFile) return null
        return try {
            file.readText()
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    /** 写盘 best-effort：缓存不可写不影响本次展示结果。 */
    private fun writeCache(body: String) {
        try {
            val dir = libraryDir
            dir.mkdirs()
            val tmp = File(dir, "library.json.tmp")
            tmp.writeText(body)
            val target = libraryCache.toPath()
            try {
                Files.move(
                    tmp.toPath(),
                    target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), target, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            // 缓存写入失败时继续使用网络结果。
        } catch (e: SecurityException) {
            // 同上。
        }
    }

    private fun readLrcCache(url: String): String? {
        val file = lrcFile(url)
        if (!file.isFile || file.length() == 0L) return null
        return try {
            file.readText()
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    private fun writeLrcCache(url: String, raw: String) {
        try {
            CacheFiles.lrcFile(filesDir, url).apply { parentFile?.mkdirs() }.writeText(raw)
        } catch (e: IOException) {
            // 缓存写入失败时下次重新下载。
        } catch (e: SecurityException) {
            // 同上。
        }
    }

    private fun deleteLrcCache(url: String) {
        try {
            CacheFiles.lrcFile(filesDir, url).delete()
        } catch (e: SecurityException) {
            // 无法删除时保留无效缓存，下次解析后仍会失败。
        }
    }

    private fun lrcFile(url: String): File = CacheFiles.lrcFile(filesDir, url)

    companion object {
        const val LIBRARY_URL =
            "https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/library.json"
    }
}
