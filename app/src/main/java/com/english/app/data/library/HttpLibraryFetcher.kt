package com.english.app.data.library

import com.english.app.data.net.RemoteUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** 用 HttpURLConnection 拉取 UTF-8 文本；非 2xx 或网络异常都视为失败。 */
class HttpLibraryFetcher : LibraryFetcher {

    override suspend fun fetch(url: String): FetchResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(RemoteUrl.encoded(url)).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (connection.responseCode !in 200..299) {
                return@withContext FetchResult.Failure
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            FetchResult.Success(body)
        } catch (e: IOException) {
            FetchResult.Failure
        } catch (e: SecurityException) {
            FetchResult.Failure
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000
    }
}
