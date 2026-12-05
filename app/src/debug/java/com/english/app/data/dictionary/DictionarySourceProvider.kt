package com.english.app.data.dictionary

import android.content.Context

/** debug 变体：词典来自内置 assets fixture。 */
internal fun createDictionarySource(
    context: Context,
    installer: DictionaryInstaller,
): DictionarySource = AssetDictionarySource(context, installer)