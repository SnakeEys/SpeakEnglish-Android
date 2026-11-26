package com.english.app.data.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelDownloaderTest {

    @Test
    fun rangeHeaderFor_noExistingBytesReturnsNull() {
        assertNull(rangeHeaderFor(0L))
    }

    @Test
    fun rangeHeaderFor_existingBytesRequestsRemainder() {
        assertEquals("bytes=1024-", rangeHeaderFor(1024L))
    }
}
