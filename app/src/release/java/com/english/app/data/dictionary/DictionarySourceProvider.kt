package com.english.app.data.dictionary

import android.content.Context

/** release 变体：不内置词典，首次查词按远端 manifest 下载。 */
internal fun createDictionarySource(
    context: Context,
    installer: DictionaryInstaller,
): DictionarySource = RemoteDictionarySource(context.filesDir, installer)