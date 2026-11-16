package com.english.app.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** 二进制下载（音频等）：先写 `<target>.tmp` 再改名，失败时清理临时文件。 */
interface BinaryFetcher {
    suspend fun download(url: String, target: File): Boolean
}

class HttpBinaryFetcher : BinaryFetcher {

    override suspend fun download(url: String, target: File): Boolean = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        val tmp = File(target.path + ".tmp")
        try {
            connection = URL(RemoteUrl.encoded(url)).openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            if (connection.responseCode !in 200..299) {
                return@withContext false
            }
            target.parentFile?.mkdirs()
            FileOutputStream(tmp).use { output ->
                connection.inputStream.use { input -> input.copyTo(output) }
            }
            if (tmp.renameTo(target)) {
                true
            } else {
                tmp.delete()
                false
            }
        } catch (e: IOException) {
            tmp.delete()
            false
        } catch (e: SecurityException) {
            tmp.delete()
            false
        } finally {
            connection?.disconnect()
            if (tmp.exists()) tmp.delete()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 30_000
    }
}
