package com.english.app.data.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelStateMappingTest {

    @Test
    fun notImplemented_mapsToUnsupported() {
        assertEquals(ModelState.Unsupported, ModelInstall.NotImplemented.toModelState())
    }

    @Test
    fun missing_mapsToNotReady() {
        val missing = listOf("vocab.json")
        assertEquals(ModelState.NotReady(missing), ModelInstall.Missing(missing).toModelState())
    }
}
