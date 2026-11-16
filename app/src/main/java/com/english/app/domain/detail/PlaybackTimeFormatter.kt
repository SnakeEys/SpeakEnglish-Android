package com.english.app.domain.detail

import java.util.Locale

/** 播放位置/时长文本：小于 1 小时输出 `mm:ss`，否则输出 `HH:mm:ss`。 */
object PlaybackTimeFormatter {

    fun format(positionMs: Long): String {
        val totalSeconds = positionMs.coerceAtLeast(0L) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
