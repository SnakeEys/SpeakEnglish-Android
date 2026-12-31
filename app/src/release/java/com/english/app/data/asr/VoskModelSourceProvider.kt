package com.english.app.data.asr

import android.content.Context

/** release 变体：从远端桶下载模型压缩包，模型包不打包进 APK。 */
@Suppress("UNUSED_PARAMETER")
internal fun createVoskModelSource(context: Context): VoskModelSource = RemoteVoskModelSource()
