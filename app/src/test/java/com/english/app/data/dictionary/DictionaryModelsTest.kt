package com.english.app.data.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DictionaryModelsTest {

    @Test
    fun manifestParser_parsesVersionShaAndSize() {
        val manifest = DictionaryManifestParser.parse(
            """{"version":3,"sha256":"${"a".repeat(64)}","size":12345}""",
        )

        assertEquals(3, manifest.version)
        assertEquals("a".repeat(64), manifest.sha256)
        assertEquals(12345L, manifest.sizeBytes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun manifestParser_rejectsBadSha() {
        DictionaryManifestParser.parse("""{"version":1,"sha256":"abc","size":10}""")
    }

    @Test
    fun lemmas_coversPossessivePluralAndVerbs() {
        assertEquals(
            listOf("learning", "learn", "learne"),
            DictionaryLemmas.candidates("Learning"),
        )
        assertTrue(DictionaryLemmas.candidates("studies").contains("study"))
        assertTrue(DictionaryLemmas.candidates("stopped").contains("stop"))
        assertTrue(DictionaryLemmas.candidates("john's").contains("john"))
    }

    @Test
    fun unzip_acceptsOnlySingleDbEntry() {
        val dir = createTempDir(prefix = "dict-unzip")
        try {
            val zip = File(dir, "ok.zip")
            ZipOutputStream(zip.outputStream()).use { out ->
                out.putNextEntry(ZipEntry(DictionaryFiles.DB_FILE))
                out.write("fake-sqlite".toByteArray())
                out.closeEntry()
            }
            val extracted = unzipDictionary(zip, File(dir, "staging"))
            assertTrue(extracted != null && extracted.length() > 0)

            val badZip = File(dir, "bad.zip")
            ZipOutputStream(badZip.outputStream()).use { out ->
                out.putNextEntry(ZipEntry("../evil.db"))
                out.write(byteArrayOf(1))
                out.closeEntry()
            }
            assertNull(unzipDictionary(badZip, File(dir, "staging2")))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun installedRequiresDbAndVersionFile() {
        val dir = createTempDir(prefix = "dict-files")
        try {
            val root = File(dir, "files")
            assertTrue(!DictionaryFiles.isInstalled(root))
            DictionaryFiles.dictionaryDir(root).mkdirs()
            File(DictionaryFiles.dictionaryDir(root), DictionaryFiles.DB_FILE).writeText("x")
            assertTrue(!DictionaryFiles.isInstalled(root))
            File(DictionaryFiles.dictionaryDir(root), DictionaryFiles.VERSION_FILE).writeText("2")
            assertTrue(DictionaryFiles.isInstalled(root))
            assertEquals(2, DictionaryFiles.localVersion(root))
        } finally {
            dir.deleteRecursively()
        }
    }
}