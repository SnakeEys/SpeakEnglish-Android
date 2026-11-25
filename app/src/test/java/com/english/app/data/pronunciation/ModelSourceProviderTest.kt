package com.english.app.data.pronunciation

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSourceProviderTest {

    @Test
    fun createModelSource_debugVariant_usesBundledAssets() {
        assertTrue(createModelSource(NoopAssetProvider) is AssetModelSource)
    }

    private object NoopAssetProvider : AssetProvider {
        override fun list(dir: String): List<String> = emptyList()
        override fun readText(path: String): String = ""
        override fun copyTo(path: String, target: File) = Unit
    }
}
