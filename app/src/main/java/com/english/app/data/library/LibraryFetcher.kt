package com.english.app.data.library

sealed interface FetchResult {
    data class Success(val body: String) : FetchResult
    data object Failure : FetchResult
}

/** 远程文本拉取；抽出接口以便在 JVM 测试中替换网络。 */
interface LibraryFetcher {
    suspend fun fetch(url: String): FetchResult
}
