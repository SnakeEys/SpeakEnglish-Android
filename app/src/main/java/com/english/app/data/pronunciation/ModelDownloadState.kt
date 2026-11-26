package com.english.app.data.pronunciation

/** 模型下载通道的状态；与 [ModelState]（模型可用性）分开，避免把下载进度塞进评分状态。 */
sealed interface ModelDownloadState {

    data object Idle : ModelDownloadState

    data class Downloading(val percent: Int) : ModelDownloadState

    data object Verifying : ModelDownloadState

    data object Installing : ModelDownloadState

    data class Completed(val version: String) : ModelDownloadState

    data class Failed(val message: String) : ModelDownloadState
}
