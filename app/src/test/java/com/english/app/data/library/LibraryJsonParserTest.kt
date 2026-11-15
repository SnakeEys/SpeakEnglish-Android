package com.english.app.data.library

import com.english.app.domain.model.LibraryDiagnostic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryJsonParserTest {

    @Test
    fun parse_validLibrary_returnsSnapshotWithFields() {
        val result = LibraryJsonParser.parse(
            library(
                items = """
                    {"id":"20261114-1","title":"AI News","date":"2026-11-14",
                     "category":"Science-and-Technology","category_cn":"科学技术",
                     "source_page":"https://example.com/1","mp3_url":"https://cdn.example.com/1.mp3",
                     "txt_url":"https://cdn.example.com/1.txt","lrc_url":"https://cdn.example.com/1.lrc"}
                """,
            ),
        )

        val snapshot = success(result)
        assertEquals("2026-11-14T22:57:25+00:00", snapshot.updatedAt)
        assertEquals(1, snapshot.count)
        assertEquals(listOf("科学技术"), snapshot.categories.map { it.name })
        assertEquals(0, snapshot.skippedItemCount)
        assertTrue(snapshot.diagnostics.isEmpty())
        val item = snapshot.items.single()
        assertEquals("20261114-1", item.id)
        assertEquals("AI News", item.title)
        assertEquals("2026-11-14", item.date)
        assertEquals("Science-and-Technology", item.category)
        assertEquals("科学技术", item.categoryCn)
        assertEquals("https://example.com/1", item.sourcePage)
        assertEquals("https://cdn.example.com/1.mp3", item.mp3Url)
        assertEquals("https://cdn.example.com/1.txt", item.txtUrl)
        assertEquals("https://cdn.example.com/1.lrc", item.lrcUrl)
    }

    @Test
    fun parse_countMismatch_keepsSuccessAndFlagsDiagnostic() {
        val result = LibraryJsonParser.parse(
            library(count = 5, items = itemJson("a") + "," + itemJson("b")),
        )

        val snapshot = success(result)
        assertEquals(2, snapshot.items.size)
        assertTrue(snapshot.diagnostics.contains(LibraryDiagnostic.COUNT_MISMATCH))
    }

    @Test
    fun parse_duplicateId_keepsFirstAndFlagsDiagnostic() {
        val result = LibraryJsonParser.parse(
            library(count = 2, items = itemJson("dup", "First") + "," + itemJson("dup", "Second")),
        )

        val snapshot = success(result)
        assertEquals(1, snapshot.items.size)
        assertEquals("First", snapshot.items.single().title)
        assertTrue(snapshot.diagnostics.contains(LibraryDiagnostic.DUPLICATE_ID))
    }

    @Test
    fun parse_itemWithMissingTitle_isSkippedAndCounted() {
        val badItem = """{"id":"bad","date":"2026-11-14","category":"c","category_cn":"类",
            "source_page":"https://e.com","mp3_url":"https://cdn.example.com/bad.mp3"}"""
        val result = LibraryJsonParser.parse(
            library(count = 2, items = itemJson("good") + "," + badItem),
        )

        val snapshot = success(result)
        assertEquals(listOf("good"), snapshot.items.map { it.id })
        assertEquals(1, snapshot.skippedItemCount)
    }

    @Test
    fun parse_httpMp3_isSkipped() {
        val badItem = """{"id":"bad","title":"t","date":"2026-11-14","category":"c",
            "category_cn":"类","source_page":"https://e.com","mp3_url":"http://cdn.example.com/a.mp3"}"""
        val result = LibraryJsonParser.parse(library(count = 1, items = badItem))

        val snapshot = success(result)
        assertTrue(snapshot.items.isEmpty())
        assertEquals(1, snapshot.skippedItemCount)
    }

    @Test
    fun parse_nonHttpsTxtUrl_skipsItem() {
        val result = LibraryJsonParser.parse(
            library(items = itemJson("a", txtUrl = "http://cdn.example.com/a.txt")),
        )

        val snapshot = success(result)
        assertTrue(snapshot.items.isEmpty())
        assertEquals(1, snapshot.skippedItemCount)
    }

    @Test
    fun parse_absentOrBlankOptionalUrls_becomeNull() {
        val minimalItem = """{"id":"a","title":"t","date":"2026-11-14","category":"c",
            "category_cn":"类","source_page":"https://e.com",
            "mp3_url":"https://cdn.example.com/a.mp3"}"""
        val absent = success(LibraryJsonParser.parse(library(items = minimalItem)))
        assertNull(absent.items.single().lrcUrl)
        assertNull(absent.items.single().txtUrl)

        val blank = success(
            LibraryJsonParser.parse(
                library(items = itemJson("a").replace("\"lrc_url\":null", "\"lrc_url\":\"  \"")),
            ),
        )
        assertNull(blank.items.single().lrcUrl)
    }

    @Test
    fun parse_emptyItems_isSuccess() {
        val snapshot = success(LibraryJsonParser.parse(library(count = 0, items = "")))

        assertTrue(snapshot.items.isEmpty())
        assertTrue(snapshot.diagnostics.isEmpty())
    }

    @Test
    fun parse_unknownFields_areIgnored() {
        val snapshot = success(
            LibraryJsonParser.parse(
                library(items = itemJson("a").replace("\"title\"", "\"extra\":12,\"title\""))
                    .replace("\"updated_at\"", "\"server\":\"x\",\"updated_at\""),
            ),
        )

        assertEquals("a", snapshot.items.single().id)
    }

    @Test
    fun parse_rootProblems_returnMalformed() {
        assertEquals(
            LibraryParseResult.Malformed,
            LibraryJsonParser.parse("""{"count":0,"categories":[],"items":[]}"""),
        )
        assertEquals(
            LibraryParseResult.Malformed,
            LibraryJsonParser.parse(library(count = -1, items = "")),
        )
        assertEquals(
            LibraryParseResult.Malformed,
            LibraryJsonParser.parse("""{"updated_at":"x","count":0,"categories":[]}"""),
        )
        assertEquals(
            LibraryParseResult.Malformed,
            LibraryJsonParser.parse("""[{"updated_at":"x"}]"""),
        )
        assertEquals(LibraryParseResult.Malformed, LibraryJsonParser.parse("not json"))
        assertEquals(
            LibraryParseResult.Malformed,
            LibraryJsonParser.parse(
                library(items = "").replace("\"categories\":[{\"name\":\"科学技术\",\"count\":1}]", "\"categories\":{}"),
            ),
        )
        assertEquals(
            LibraryParseResult.Malformed,
            LibraryJsonParser.parse(
                library(items = "").replace("\"name\":\"科学技术\"", "\"name\":\" \""),
            ),
        )
    }

    private fun success(result: LibraryParseResult): com.english.app.domain.model.LibrarySnapshot {
        assertTrue("expected Success but was $result", result is LibraryParseResult.Success)
        return (result as LibraryParseResult.Success).snapshot
    }

    private fun library(
        updatedAt: String = "2026-11-14T22:57:25+00:00",
        count: Int = 1,
        items: String,
    ): String = """{"updated_at":"$updatedAt","count":$count,
        "categories":[{"name":"科学技术","count":1}],"items":[$items]}"""

    private fun itemJson(
        id: String,
        title: String = "Title $id",
        txtUrl: String = "https://cdn.example.com/$id.txt",
    ): String = """{"id":"$id","title":"$title","date":"2026-11-14",
        "category":"Science-and-Technology","category_cn":"科学技术",
        "source_page":"https://example.com/$id","mp3_url":"https://cdn.example.com/$id.mp3",
        "txt_url":"$txtUrl","lrc_url":null}"""
}
