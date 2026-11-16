package com.english.app.domain.detail

import com.english.app.data.shadowing.LrcLine

/** 返回当前应高亮的行下标；早于首行时间或列表为空时返回 -1。 */
object LrcHighlighter {
    fun currentLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
