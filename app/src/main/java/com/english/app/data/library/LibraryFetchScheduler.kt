package com.english.app.data.library

import android.content.SharedPreferences
import com.english.app.domain.library.FetchWindow
import java.time.ZoneId

/** 记录最近一次成功拉取所属的内容日，用于判断是否跨内容日。 */
class LibraryFetchScheduler(
    private val prefs: SharedPreferences,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun shouldFetch(): Boolean = FetchWindow.contentDay(clock(), zone) > lastContentDay()

    fun markFetchedNow() {
        prefs.edit().putLong(KEY_LAST_CONTENT_DAY, FetchWindow.contentDay(clock(), zone)).apply()
    }

    fun lastContentDay(): Long = prefs.getLong(KEY_LAST_CONTENT_DAY, Long.MIN_VALUE)

    companion object {
        const val PREFS_NAME = "library_fetch"
        const val KEY_LAST_CONTENT_DAY = "library_last_fetch_content_day"
    }
}
