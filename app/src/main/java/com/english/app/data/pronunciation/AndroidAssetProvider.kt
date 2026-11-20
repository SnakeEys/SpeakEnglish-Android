package com.english.app.data.pronunciation

import android.content.res.AssetManager
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

/** 运行时 [AssetProvider]：包内 `.onnx` 未压缩，可走 fd 流避免二次拷贝。 */
class AndroidAssetProvider(private val assets: AssetManager) : AssetProvider {

    override fun list(dir: String): List<String> = assets.list(dir)?.toList().orEmpty()

    override fun readText(path: String): String =
        assets.open(path).bufferedReader().use { it.readText() }

    override fun copyTo(path: String, target: File) {
        target.parentFile?.mkdirs()
        openAsset(path).use { source ->
            FileOutputStream(target).use { sink ->
                source.copyTo(sink)
                sink.flush()
                sink.fd.sync()
            }
        }
    }

    private fun openAsset(path: String): InputStream = try {
        assets.openFd(path).createInputStream()
    } catch (e: FileNotFoundException) {
        assets.open(path)
    } catch (e: IOException) {
        assets.open(path)
    }
}
