package com.english.app.data.pronunciation

import java.io.File

/**
 * 模型装配入口：把选定的 [ModelSource] 结果原样交给调用方。
 *
 * 不做兜底切换（远端失败不自动改用 assets），避免掩盖配置错误。
 */
class ModelInstaller(private val source: ModelSource) {

    suspend fun install(targetDir: File): ModelInstall = source.obtain(targetDir)
}
