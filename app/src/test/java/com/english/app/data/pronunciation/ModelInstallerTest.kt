package com.english.app.data.pronunciation

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.Rule

class ModelInstallerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun remoteSource_reportsNotImplementedAndCreatesNothing() = runBlocking {
        val target = File(tmp.root, "filesDir/models")

        val result = ModelInstaller(RemoteModelSource()).install(target)

        assertEquals(ModelInstall.NotImplemented, result)
        assertFalse(target.exists())
    }

    @Test
    fun installer_passesThroughSourceResultWithoutFallback() = runBlocking {
        val target = File(tmp.root, "filesDir/models")
        val failing = object : ModelSource {
            override suspend fun obtain(targetDir: File): ModelInstall =
                ModelInstall.Failed("网络不可用")
        }

        val result = ModelInstaller(failing).install(target)

        assertEquals(ModelInstall.Failed("网络不可用"), result)
        assertFalse(target.exists())
    }
}
