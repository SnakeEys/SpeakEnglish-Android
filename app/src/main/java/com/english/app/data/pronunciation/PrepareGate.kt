package com.english.app.data.pronunciation

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 首拷/下载的单飞闸门：并发调用串行化，后到者在前者结束后重新执行 block。
 *
 * 使用方在 block 内重新判断状态，因此重复调用既不会重复拷贝，也不会并发建会话。
 */
class PrepareGate {

    private val mutex = Mutex()

    suspend fun <T> once(block: suspend () -> T): T = mutex.withLock { block() }
}
