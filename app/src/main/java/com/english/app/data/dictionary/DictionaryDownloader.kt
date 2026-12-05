package com.english.app.data.dictionary

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 词典包下载器：写入 `dictionary.zip.part`，已有字节时用 `Range` 续传。
 * 与模型下载器同一策略：服务端不支持 Range 返回 200 时清空重下；416 视为已完整。
 */
class DictionaryDownloader(
    private val downloadDir: File,
    private val open: (String) -> HttpURLConnection = { url ->
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
        }
    },
    private val expectedSize: Long = -1L,
) {

    suspend fun download(url: String, onProgress: (percent: Int) -> Unit): Result<File> {
        downloadDir.mkdirs()
        val part = File(downloadDir, DictionaryFiles.PART_FILE)
        val startBytes = if (part.isFile) part.length() else 0L
        val connection = open(url)
        try {
            if (startBytes > 0L) {
                connection.setRequestProperty("Range", "bytes=$startBytes-")
            }
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_PARTIAL) {
                val append = code == HttpURLConnection.HTTP_PARTIAL && startBytes > 0L
                val contentLength = connection.contentLengthLong
                val total = when {
                    expectedSize > 0 -> expectedSize
                    contentLength > 0 -> startBytes + contentLength
                    else -> -1L
                }
                var written = if (append) startBytes else 0L
                FileOutputStream(part, append).use { sink ->
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            sink.write(buffer, 0, read)
                            written += read
                            onProgress(percentOf(written, total))
                        }
                        sink.flush()
                    }
                }
                onProgress(percentOf(written, total))
                return Result.success(part)
            }
            if (code == 416) {
                onProgress(100)
                return Result.success(part)
            }
            return Result.failure(IOException("词典下载失败 HTTP $code"))
        } catch (e: IOException) {
            return Result.failure(e)
        } finally {
            connection.disconnect()
        }
    }

    private fun percentOf(written: Long, total: Long): Int =
        if (total <= 0L) 0 else ((written * 100) / total).toInt().coerceIn(0, 100)

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_BYTES = 32 * 1024
    }
}