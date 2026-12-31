package com.english.app.data.asr

import java.io.File

/** Vosk 模型在 filesDir 下的目录布局与安装判定；与发音评分模型目录互不影响。 */
object VoskModelFiles {
    const val MODEL_DIR = "vosk-model"
    const val DOWNLOAD_DIR = "vosk-model-download"
    const val STAGING_DIR = "vosk-model-staging"
    const val BACKUP_DIR = "vosk-model.old"
    const val ZIP_FILE = "vosk-model-small-en-us-0.15.zip"
    const val VERSION_FILE = "vosk_model_version.txt"
    const val REQUIRED_FILE = "am/final.mdl"

    fun modelDir(filesDir: File): File = File(filesDir, MODEL_DIR)

    fun downloadDir(filesDir: File): File = File(filesDir, DOWNLOAD_DIR)

    fun stagingDir(filesDir: File): File = File(filesDir, STAGING_DIR)

    fun versionFile(filesDir: File): File = File(modelDir(filesDir), VERSION_FILE)

    /** 已安装：模型主体文件存在且版本文件非空。 */
    fun isInstalled(filesDir: File): Boolean {
        val dir = modelDir(filesDir)
        if (!File(dir, REQUIRED_FILE).isFile) return false
        val version = versionFile(filesDir)
        return version.isFile && version.readText().trim().isNotEmpty()
    }
}
