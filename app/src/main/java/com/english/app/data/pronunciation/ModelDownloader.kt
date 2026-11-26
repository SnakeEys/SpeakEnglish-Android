package com.english.app.data.pronunciation

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 模型压缩包下载器：写入 `models.zip.part`，已有字节时用 `Range` 续传。
 *
 * 服务端不支持 `Range` 返回 `200` 时清空重下；`416` 视为已完整（交给解压校验）。
 */
class ModelDownloader(
    private val downloadDir: File,
    private val open: (String) -> HttpURLConnection = { url ->
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
        }
    },
) {

    /** 下载 [url] 到 `<downloadDir>/models.zip.part`；成功返回 `Result.success`。 */
    suspend fun download(url: String, onProgress: (percent: Int) -> Unit): Result<Unit> {
        downloadDir.mkdirs()
        val part = File(downloadDir, PART_FILE)
        val startBytes = if (part.isFile) part.length() else 0L
        val connection = open(url)
        try {
            rangeHeaderFor(startBytes)?.let { connection.setRequestProperty("Range", it) }
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK || code == PARTIAL_CONTENT) {
                val append = code == PARTIAL_CONTENT && startBytes > 0L
                val contentLength = connection.contentLengthLong
                val totalBytes = if (contentLength > 0) startBytes + contentLength else -1L
                var written = if (append) startBytes else 0L
                FileOutputStream(part, append).use { sink ->
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            sink.write(buffer, 0, read)
                            written += read
                            onProgress(percentOf(written, totalBytes))
                        }
                        sink.flush()
                    }
                }
                onProgress(percentOf(written, totalBytes))
                return Result.success(Unit)
            }
            if (code == RANGE_NOT_SATISFIABLE) {
                onProgress(100)
                return Result.success(Unit)
            }
            return Result.failure(IOException("HTTP $code"))
        } catch (e: IOException) {
            return Result.failure(e)
        } finally {
            connection.disconnect()
        }
    }

    private fun percentOf(written: Long, totalBytes: Long): Int =
        if (totalBytes > 0L) ((written * 100) / totalBytes).toInt().coerceIn(0, 100) else 0

    companion object {
        const val PART_FILE = "models.zip.part"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val BUFFER_BYTES = 8192
        private const val PARTIAL_CONTENT = 206
        private const val RANGE_NOT_SATISFIABLE = 416
    }
}

/** 续传请求头；已下载 0 字节时返回 null。 */
internal fun rangeHeaderFor(existingBytes: Long): String? =
    if (existingBytes > 0L) "bytes=$existingBytes-" else null
