package com.english.app.data.pronunciation

/** 模型可用性。UI 只消费这个状态，不直接看 ModelInstall/DataInstall。 */
sealed interface ModelState {

    data object NotPrepared : ModelState

    /** 首拷进行中（无进度回调，UI 用不定态环）。 */
    data object Copying : ModelState

    data class Ready(val version: String) : ModelState

    data class NotReady(val missing: List<String>) : ModelState

    data class Failed(val message: String) : ModelState
}

/** 下载通道本版只有占位结果，无网络请求。 */
enum class DownloadResult { NOT_IMPLEMENTED }
