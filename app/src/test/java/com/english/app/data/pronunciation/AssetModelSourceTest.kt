package com.english.app.data.pronunciation

import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AssetModelSourceTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var sourceRoot: File
    private lateinit var target: File

    private fun prepareSource(version: String = "w2v2-espeak-cv-ft-v1") {
        sourceRoot = File(tmp.root, "assets").apply {
            deleteRecursively()
            mkdirs()
        }
        val models = File(sourceRoot, AssetModelSource.ASSET_DIR).apply { mkdirs() }
        for (name in AssetModelSource.REQUIRED) {
            File(models, name).writeText("content-of-$name")
        }
        File(models, AssetModelSource.VERSION_FILE).writeText(version)
        target = File(tmp.root, "filesDir/models")
    }

    @Test
    fun obtain_copiesEveryRequiredFile() = runBlocking {
        prepareSource()

        val result = AssetModelSource(DirAssetProvider(sourceRoot)).obtain(target)

        assertTrue(result is ModelInstall.Ready)
        result as ModelInstall.Ready
        assertEquals("w2v2-espeak-cv-ft-v1", result.version)
        assertEquals(target.absoluteFile, result.dir.absoluteFile)
        for (name in AssetModelSource.REQUIRED) {
            val expected = if (name == AssetModelSource.VERSION_FILE) {
                "w2v2-espeak-cv-ft-v1"
            } else {
                "content-of-$name"
            }
            assertEquals(expected, File(target, name).readText())
        }
    }

    @Test
    fun obtain_secondRunLeavesFilesUntouched() = runBlocking {
        prepareSource()
        val source = AssetModelSource(DirAssetProvider(sourceRoot))
        source.obtain(target)

        val versionFile = File(target, AssetModelSource.VERSION_FILE)
        val pinned = 1_000_000_000_000L
        assertTrue(versionFile.setLastModified(pinned))

        val result = source.obtain(target)

        assertTrue(result is ModelInstall.Ready)
        assertEquals(pinned, versionFile.lastModified())
    }

    @Test
    fun obtain_replacesFilesWhenAssetVersionDiffers() = runBlocking {
        prepareSource()
        AssetModelSource(DirAssetProvider(sourceRoot)).obtain(target)

        prepareSource(version = "w2v2-espeak-cv-ft-v2")
        File(File(sourceRoot, AssetModelSource.ASSET_DIR), "vocab.json").writeText("new-vocab")

        val result = AssetModelSource(DirAssetProvider(sourceRoot)).obtain(target)

        assertTrue(result is ModelInstall.Ready)
        assertEquals("w2v2-espeak-cv-ft-v2", (result as ModelInstall.Ready).version)
        assertEquals("new-vocab", File(target, "vocab.json").readText())
    }

    @Test
    fun obtain_reportsMissingFilesWithoutWritingAnything() = runBlocking {
        prepareSource()
        File(File(sourceRoot, AssetModelSource.ASSET_DIR), "silero_vad.onnx").delete()

        val result = AssetModelSource(DirAssetProvider(sourceRoot)).obtain(target)

        assertTrue(result is ModelInstall.Missing)
        assertEquals(listOf("silero_vad.onnx"), (result as ModelInstall.Missing).missing)
        assertFalse(target.exists())
    }

    @Test
    fun obtain_cleansUpPartFileWhenCopyFails() = runBlocking {
        prepareSource()
        val failing = DirAssetProvider(sourceRoot, failOn = "models/wav2vec2_espeak_int8.onnx")

        val result = AssetModelSource(failing).obtain(target)

        assertTrue(result is ModelInstall.Failed)
        val leftovers = target.listFiles()?.filter { it.name.endsWith(".part") }.orEmpty()
        assertTrue(leftovers.isEmpty())
    }

    private class DirAssetProvider(
        private val root: File,
        private val failOn: String? = null,
    ) : AssetProvider {

        override fun list(dir: String): List<String> =
            File(root, dir).list()?.toList().orEmpty()

        override fun readText(path: String): String = File(root, path).readText()

        override fun copyTo(path: String, target: File) {
            if (path == failOn) throw IOException("模拟写入失败")
            target.parentFile?.mkdirs()
            File(root, path).copyTo(target, overwrite = true)
        }
    }
}
