package com.english.app.ui.common

/** 按 key 记录上次放行时刻；窗口内的重复调用返回 false。 */
class OperationThrottle(
    private val windowMs: Long = 800L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lastAcquired = mutableMapOf<String, Long>()

    fun tryAcquire(key: String): Boolean {
        val now = clock()
        val last = lastAcquired[key]
        if (last != null && now - last < windowMs) return false
        lastAcquired[key] = now
        return true
    }
}
