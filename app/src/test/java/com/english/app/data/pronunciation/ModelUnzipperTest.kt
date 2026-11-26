package com.english.app.data.pronunciation

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelUnzipperTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val payload = ModelFiles.PAYLOAD

    @Test
    fun unzip_flatArchiveSucceeds() {
        val zip = zipOf(payload.associateWith { "v1" })
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isSuccess)
        assertTrue(payload.all { File(staging, it).isFile })
    }

    @Test
    fun unzip_singleTopLevelDirectoryIsFlattened() {
        val zip = zipOf(payload.associateWith { "wav2vec2_espeak_int8/$it" })
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isSuccess)
        assertTrue(payload.all { File(staging, it).isFile })
        assertFalse(File(staging, "wav2vec2_espeak_int8").exists())
    }

    @Test
    fun unzip_missingPayloadFileFailsAndCleansStaging() {
        val zip = zipOf(mapOf(payload.first() to "only-one"))
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isFailure)
        assertFalse(staging.exists())
    }

    @Test
    fun unzip_zipSlipEntryFails() {
        val zip = zipOf(payload.associateWith { "v1" } + ("../evil.txt" to "boom"))
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isFailure)
        assertFalse(File(tmp.root, "evil.txt").exists())
    }

    @Test
    fun unzip_doesNotRequireVersionFile() {
        val zip = zipOf(payload.associateWith { "v1" })
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isSuccess)
        assertFalse(File(staging, ModelFiles.VERSION_FILE).exists())
    }

    private fun zipOf(entries: Map<String, String>): File {
        val zip = File(tmp.root, "models-${System.nanoTime()}.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            for ((name, content) in entries) {
                out.putNextEntry(ZipEntry(name))
                out.write(content.toByteArray())
                out.closeEntry()
            }
        }
        return zip
    }
}
