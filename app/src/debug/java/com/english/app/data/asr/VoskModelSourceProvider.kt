package com.english.app.data.asr

import android.content.Context
import com.english.app.data.pronunciation.AndroidAssetProvider

/** debug 变体：使用 APK 内置的模型压缩包（app/src/debug/assets/models），不发网络请求。 */
internal fun createVoskModelSource(context: Context): VoskModelSource =
    AssetVoskModelSource(AndroidAssetProvider(context.assets))
