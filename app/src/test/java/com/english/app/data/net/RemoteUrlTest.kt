package com.english.app.data.net

import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteUrlTest {

    @Test
    fun encoded_escapesBracketsQuoteAndSpaceInPath() {
        assertEquals(
            "https://h/a/%5Bb%5D%27c%20d.mp3",
            RemoteUrl.encoded("https://h/a/[b]'c d.mp3"),
        )
    }

    @Test
    fun encoded_isStableForAlreadyEncodedPath() {
        val once = RemoteUrl.encoded("https://h/a/[b]'c d.mp3")
        assertEquals(once, RemoteUrl.encoded(once))
    }

    @Test
    fun encoded_withoutPath_returnsInputUnchanged() {
        assertEquals("https://example.com", RemoteUrl.encoded("https://example.com"))
    }

    @Test
    fun encoded_withoutScheme_returnsInputUnchanged() {
        assertEquals("audio/[x].mp3", RemoteUrl.encoded("audio/[x].mp3"))
    }

    @Test
    fun encoded_queryWithoutSpecialChars_isUnchanged() {
        val url = "https://h/voase/[x].mp3?token=a1&edition=1"
        assertEquals("https://h/voase/%5Bx%5D.mp3?token=a1&edition=1", RemoteUrl.encoded(url))
    }

    @Test
    fun encoded_fragmentIsAppendedVerbatim() {
        assertEquals(
            "https://h/a%20b.mp3#frag",
            RemoteUrl.encoded("https://h/a b.mp3#frag"),
        )
    }

    @Test
    fun encoded_nonAsciiPath_isUtf8PercentEncoded() {
        assertEquals(
            "https://h/a/%E4%B8%AD.mp3",
            RemoteUrl.encoded("https://h/a/中.mp3"),
        )
    }

    @Test
    fun encoded_malformedPercent_isEscaped() {
        assertEquals("https://h/a%25.mp3", RemoteUrl.encoded("https://h/a%.mp3"))
    }
}
