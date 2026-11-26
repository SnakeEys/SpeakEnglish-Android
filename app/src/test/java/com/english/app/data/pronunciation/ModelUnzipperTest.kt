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

    private val required = ModelFiles.REQUIRED

    @Test
    fun unzip_flatArchiveSucceeds() {
        val zip = zipOf(required.associateWith { "v1" })
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isSuccess)
        assertTrue(required.all { File(staging, it).isFile })
    }

    @Test
    fun unzip_singleTopLevelDirectoryIsFlattened() {
        val zip = zipOf(required.associateWith { "wav2vec2_espeak_int8/$it" })
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isSuccess)
        assertTrue(required.all { File(staging, it).isFile })
        assertFalse(File(staging, "wav2vec2_espeak_int8").exists())
    }

    @Test
    fun unzip_missingFileFailsAndCleansStaging() {
        val zip = zipOf(mapOf(required.first() to "only-one"))
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isFailure)
        assertFalse(staging.exists())
    }

    @Test
    fun unzip_zipSlipEntryFails() {
        val zip = zipOf(required.associateWith { "v1" } + ("../evil.txt" to "boom"))
        val staging = File(tmp.root, "staging")

        val result = ModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isFailure)
        assertFalse(File(tmp.root, "evil.txt").exists())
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
