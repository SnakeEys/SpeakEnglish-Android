package com.english.app.data.pronunciation

/** release 变体：服务端下载来源，由进程内的下载管理器驱动。 */
@Suppress("UNUSED_PARAMETER")
internal fun createModelSource(assets: AssetProvider): ModelSource =
    RemoteModelSource(ModelDownloadManagerHolder.require())
