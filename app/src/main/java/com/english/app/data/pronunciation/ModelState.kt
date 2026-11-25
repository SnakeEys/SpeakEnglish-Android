package com.english.app.data.pronunciation

/** 模型可用性。UI 只消费这个状态，不直接看 ModelInstall/DataInstall。 */
sealed interface ModelState {

    data object NotPrepared : ModelState

    /** 首拷进行中（无进度回调，UI 用不定态环）。 */
    data object Copying : ModelState

    data class Ready(val version: String) : ModelState

    data class NotReady(val missing: List<String>) : ModelState

    data class Failed(val message: String) : ModelState

    /** 当前构建未提供该来源（release 的服务端下载尚未实现）。 */
    data object Unsupported : ModelState
}

/** 装配结果到 UI 状态的唯一映射。 */
internal fun ModelInstall.toModelState(): ModelState = when (this) {
    is ModelInstall.Ready -> ModelState.Ready(version)
    is ModelInstall.Missing -> ModelState.NotReady(missing)
    is ModelInstall.Failed -> ModelState.Failed(message)
    ModelInstall.NotImplemented -> ModelState.Unsupported
}
