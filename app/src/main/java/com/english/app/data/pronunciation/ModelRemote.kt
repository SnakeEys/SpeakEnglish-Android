package com.english.app.data.pronunciation

/** 模型下载的云端契约：版本文件与压缩包同目录。 */
object ModelRemote {

    const val BASE_URL =
        "https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/models/wav2vec_espeak_int8/"
    const val VERSION_FILE = "model_version.txt"
    const val ZIP_FILE = "models.zip"

    fun versionUrl(): String = BASE_URL + VERSION_FILE

    fun zipUrl(): String = BASE_URL + ZIP_FILE
}
