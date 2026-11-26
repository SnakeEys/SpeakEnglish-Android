package com.english.app.data.pronunciation

/**
 * 下载管理器的进程级持有者：由 [PronunciationModels] 构造时注入，
 * 供 release 变体的 [RemoteModelSource] 取用（变体工厂签名不携带 Context）。
 */
object ModelDownloadManagerHolder {

    @Volatile
    private var instance: ModelDownloadManager? = null

    fun install(manager: ModelDownloadManager) {
        instance = manager
    }

    fun require(): ModelDownloadManager =
        instance ?: error("ModelDownloadManager 未初始化")

    fun peek(): ModelDownloadManager? = instance
}
