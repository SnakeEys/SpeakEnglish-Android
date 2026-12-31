package com.english.app.data.asr

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VoskModelUnzipperTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun unzip_nestedModelDirIsFlattenedAndSucceeds() {
        val zip = zipOf(
            mapOf(
                "vosk-model-small-en-us-0.15/am/final.mdl" to "mdl",
                "vosk-model-small-en-us-0.15/conf/model.conf" to "conf",
            ),
        )
        val staging = File(tmp.root, "staging")

        val result = VoskModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isSuccess)
        assertTrue(File(staging, "am/final.mdl").isFile)
        assertFalse(File(staging, "vosk-model-small-en-us-0.15").exists())
    }

    @Test
    fun unzip_missingAmFinalFailsAndCleansStaging() {
        val zip = zipOf(mapOf("conf/model.conf" to "conf"))
        val staging = File(tmp.root, "staging")

        val result = VoskModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isFailure)
        assertFalse(staging.exists())
    }

    @Test
    fun unzip_zipSlipEntryFails() {
        val zip = zipOf(
            mapOf(
                "am/final.mdl" to "mdl",
                "../evil.txt" to "boom",
            ),
        )
        val staging = File(tmp.root, "staging")

        val result = VoskModelUnzipper.unzipInto(zip, staging)

        assertTrue(result.isFailure)
        assertFalse(File(tmp.root, "evil.txt").exists())
    }

    private fun zipOf(entries: Map<String, String>): File {
        val zip = File(tmp.root, "vosk-${System.nanoTime()}.zip")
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
