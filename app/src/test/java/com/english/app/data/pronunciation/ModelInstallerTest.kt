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
    fun remoteSource_withoutLocalModelTriggersDownload() = runBlocking {
        var triggered = 0
        val source = RemoteModelSource(object : ModelDownloadTrigger {
            override fun ensureDownloading() {
                triggered += 1
            }
        })

        val result = ModelInstaller(source).install(File(tmp.root, "filesDir/models"))

        assertEquals(ModelInstall.Downloading, result)
        assertEquals(1, triggered)
    }

    @Test
    fun remoteSource_withLocalModelReturnsReadyWithoutDownload() = runBlocking {
        var triggered = 0
        val source = RemoteModelSource(object : ModelDownloadTrigger {
            override fun ensureDownloading() {
                triggered += 1
            }
        })
        val target = File(tmp.root, "filesDir/models").apply { mkdirs() }
        ModelFiles.REQUIRED.forEach { File(target, it).writeText("x") }
        File(target, ModelFiles.VERSION_FILE).writeText("v1")

        val result = ModelInstaller(source).install(target)

        assertEquals(ModelInstall.Ready(target, "v1"), result)
        assertEquals(0, triggered)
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
