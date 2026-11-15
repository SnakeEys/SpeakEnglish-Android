package com.english.app.domain.model

/**
 * 与存储来源无关的音频引用：asset 内资源、网络地址，以及录音产生的本地文件（回放用）。
 */
sealed interface MediaSource {
    data class Asset(val path: String) : MediaSource
    data class Remote(val url: String) : MediaSource
    data class LocalFile(val path: String) : MediaSource
}
