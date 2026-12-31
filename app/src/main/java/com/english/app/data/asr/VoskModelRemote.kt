package com.english.app.data.asr

/** Vosk 模型托管地址与版本；地址与校验值为发布前外部前置，未确认前 release 下载不可宣称可用。 */
object VoskModelRemote {
    const val BASE_URL =
        "https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/asr/vosk-model-small-en-us-0.15/"
    const val VERSION = "0.15"

    /** 模型包 SHA-256；为空时跳过哈希校验，只做结构校验。 */
    const val ZIP_SHA256 = ""

    fun zipUrl(): String = BASE_URL + "vosk-model-small-en-us-0.15.zip"
}
