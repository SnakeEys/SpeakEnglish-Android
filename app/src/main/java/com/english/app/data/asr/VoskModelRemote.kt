package com.english.app.data.asr

/**
 * Vosk 模型托管地址与版本：debug 使用 APK 内置压缩包（app/src/debug/assets/models），
 * release 从该远端桶下载。桶内需上传与内置包相同的 `vosk-model-small-en-us-0.15.zip`。
 */
object VoskModelRemote {
    const val BASE_URL =
        "https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/asr/vosk-model-small-en-us-0.15/"
    const val VERSION = "0.15"

    /** 官方 vosk-model-small-en-us-0.15.zip（41,205,931 字节）的 SHA-256。 */
    const val ZIP_SHA256 = "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"

    fun zipUrl(): String = BASE_URL + "vosk-model-small-en-us-0.15.zip"
}
