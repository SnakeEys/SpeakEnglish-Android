package com.english.app.data.dictionary

import android.content.Context
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 词典来源：debug 用 assets fixture，release 走远端下载；变体工厂见各源集。 */
interface DictionarySource {
    suspend fun ensureReady(onProgress: (Int) -> Unit): DictionaryInstallResult
}

/** debug：把 assets 里的词典 fixture 首拷到安装目录。 */
class AssetDictionarySource(
    private val context: Context,
    private val installer: DictionaryInstaller,
    private val version: Int = ASSET_VERSION,
) : DictionarySource {

    override suspend fun ensureReady(onProgress: (Int) -> Unit): DictionaryInstallResult {
        onProgress(0)
        val fixture = withContext(Dispatchers.IO) {
            val out = File(context.cacheDir, "dictionary-asset/${DictionaryFiles.DB_FILE}")
            out.parentFile?.mkdirs()
            try {
                context.assets.open("$ASSET_DIR/${DictionaryFiles.DB_FILE}").use { input ->
                    out.outputStream().use { sink -> input.copyTo(sink) }
                }
                out
            } catch (e: IOException) {
                null
            }
        } ?: return DictionaryInstallResult.Failed("未找到内置词典")
        onProgress(50)
        val result = withContext(Dispatchers.IO) { installer.installFromDatabase(fixture, version) }
        fixture.delete()
        onProgress(100)
        return result
    }

    private companion object {
        const val ASSET_DIR = "dictionary"
        const val ASSET_VERSION = 1
    }
}

/** release：取 manifest → 版本不同才下载 → 校验/解压/安装。 */
class RemoteDictionarySource(
    private val filesDir: File,
    private val installer: DictionaryInstaller,
    private val downloaderFactory: (Long) -> DictionaryDownloader = { size ->
        DictionaryDownloader(DictionaryFiles.downloadDir(filesDir), expectedSize = size)
    },
    private val fetchManifest: suspend () -> String = { fetchUrl(DictionaryRemote.manifestUrl()) },
) : DictionarySource {

    override suspend fun ensureReady(onProgress: (Int) -> Unit): DictionaryInstallResult {
        val local = DictionaryFiles.localVersion(filesDir)
        val manifest = try {
            DictionaryManifestParser.parse(fetchManifest())
        } catch (e: Exception) {
            return DictionaryInstallResult.Failed("获取词典清单失败：${e.message ?: "网络错误"}")
        }
        if (local == manifest.version && DictionaryFiles.isInstalled(filesDir)) {
            onProgress(100)
            return DictionaryInstallResult.Ready(manifest.version)
        }
        val downloader = downloaderFactory(manifest.sizeBytes)
        val part = downloader.download(DictionaryRemote.zipUrl(), onProgress).getOrElse { error ->
            return DictionaryInstallResult.Failed("词典下载失败：${error.message ?: "网络错误"}")
        }
        onProgress(100)
        val result = withContext(Dispatchers.IO) {
            installer.installFromZip(part, manifest)
        }
        if (result is DictionaryInstallResult.Ready) {
            part.delete()
        }
        return result
    }

    private companion object {
        suspend fun fetchUrl(url: String): String = withContext(Dispatchers.IO) {
            val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
}