package com.english.app.data.asr

import com.english.app.data.pronunciation.AssetProvider
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VoskModelSourceTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private class FakeAssets(private val files: Map<String, ByteArray>) : AssetProvider {
        override fun list(dir: String): List<String> = emptyList()

        override fun readText(path: String): String = ""

        override fun copyTo(path: String, target: File) {
            val bytes = files[path] ?: throw FileNotFoundException(path)
            target.writeBytes(bytes)
        }
    }

    @Test
    fun assetSourceCopiesZipAndReportsProgress() = runBlocking {
        val bytes = "zip-bytes".toByteArray()
        val source = AssetVoskModelSource(FakeAssets(mapOf("models/vosk.zip" to bytes)), "models/vosk.zip")
        val target = File(tmp.root, "download/vosk.zip")
        val progress = ArrayList<Int>()

        source.obtainZip(target) { progress += it }

        assertArrayEquals(bytes, target.readBytes())
        assertEquals(listOf(0, 100), progress)
        assertFalse(File(target.parentFile, "vosk.zip.part").exists())
    }

    @Test
    fun assetSourceMissingAssetFailsAndCleansPart() = runBlocking {
        val source = AssetVoskModelSource(FakeAssets(emptyMap()), "models/vosk.zip")
        val target = File(tmp.root, "download/vosk.zip")

        val error = runCatching { source.obtainZip(target) {} }.exceptionOrNull()

        assertTrue(error is IOException)
        assertFalse(target.exists())
        assertFalse(File(target.parentFile, "vosk.zip.part").exists())
    }
}
