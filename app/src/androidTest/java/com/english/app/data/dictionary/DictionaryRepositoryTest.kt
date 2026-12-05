package com.english.app.data.dictionary

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class DictionaryRepositoryTest {

    private lateinit var context: Context
    private lateinit var filesDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        filesDir = context.filesDir
        DictionaryFiles.dictionaryDir(filesDir).deleteRecursively()
        val installer = DictionaryInstaller(filesDir)
        val source = AssetDictionarySource(context, installer)
        val result = kotlinx.coroutines.runBlocking { source.ensureReady { } }
        assertTrue("fixture 安装失败: $result", result is DictionaryInstallResult.Ready)
    }

    @After
    fun tearDown() {
        DictionaryFiles.dictionaryDir(filesDir).deleteRecursively()
        DictionaryFiles.stagingDir(filesDir).deleteRecursively()
    }

    @Test
    fun lookup_hitsExactWordAndReportsNotFound() {
        val repository = DictionaryRepository(filesDir) { DictionaryState.Ready(1) }
        try {
            assertEquals(LookupOutcome.Found("你好；喂"), repository.lookup("Hello"))
            assertEquals(LookupOutcome.NotFound, repository.lookup("zzzz-not-in-dictionary"))
        } finally {
            repository.close()
        }
    }

    @Test
    fun lookup_fallsBackToLemma() {
        val repository = DictionaryRepository(filesDir) { DictionaryState.Ready(1) }
        try {
            assertEquals(LookupOutcome.Found("收到；接收"), repository.lookup("receiving"))
        } finally {
            repository.close()
        }
    }

    @Test
    fun lookup_reportsNotReadyWithoutInstall() {
        DictionaryFiles.dictionaryDir(filesDir).deleteRecursively()
        val repository = DictionaryRepository(filesDir) { DictionaryState.NotInstalled }
        try {
            assertEquals(LookupOutcome.NotReady(DictionaryState.NotInstalled), repository.lookup("hello"))
        } finally {
            repository.close()
        }
    }

    @Test
    fun installer_rejectsShaMismatchAndKeepsOldVersion() {
        val oldDir = DictionaryFiles.dictionaryDir(filesDir)
        val oldVersion = DictionaryFiles.localVersion(filesDir)

        val zip = File(context.cacheDir, "bad-dictionary.zip")
        buildZip(zip, oldDir)
        val manifest = DictionaryManifest(
            version = 2,
            sha256 = "0".repeat(64),
            sizeBytes = zip.length(),
        )
        val result = DictionaryInstaller(filesDir).installFromZip(zip, manifest)

        assertTrue(result is DictionaryInstallResult.Failed)
        assertEquals(oldVersion, DictionaryFiles.localVersion(filesDir))
        assertTrue(DictionaryFiles.isInstalled(filesDir))
        zip.delete()
    }

    @Test
    fun installer_installsValidZipWithMatchingSha() {
        val zip = File(context.cacheDir, "good-dictionary.zip")
        buildZip(zip, DictionaryFiles.dictionaryDir(filesDir))
        val manifest = DictionaryManifest(1, sha256(zip), zip.length())

        val result = DictionaryInstaller(filesDir).installFromZip(zip, manifest)

        assertTrue(result is DictionaryInstallResult.Ready)
        assertEquals(1, DictionaryFiles.localVersion(filesDir))
        zip.delete()
    }

    private fun buildZip(target: File, sourceDir: File) {
        target.parentFile?.mkdirs()
        ZipOutputStream(target.outputStream()).use { out ->
            out.putNextEntry(ZipEntry(DictionaryFiles.DB_FILE))
            File(sourceDir, DictionaryFiles.DB_FILE).inputStream().use { it.copyTo(out) }
            out.closeEntry()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}