package com.english.app.data.shadowing

/** 一行有效 LRC 歌词：起始时间与显示文本。 */
data class LrcLine(val startMs: Long, val text: String)

/**
 * 解析 LRC 文本，只保留带时间标签且有文本的行。
 * 支持 `[mm:ss]`、`[mm:ss.f]`、`[mm:ss.ff]`、`[mm:ss.fff]`（小数部分按 3 位换算毫秒）。
 */
object LrcParser {
    private val linePattern = Regex("^\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?](.*)$")
    private val maxMinutes = 999
    private val maxSeconds = 59

    fun parse(raw: String): List<LrcLine> {
        val lines = mutableListOf<LrcLine>()
        for (rawLine in raw.lineSequence()) {
            val match = linePattern.matchEntire(rawLine.trim()) ?: continue
            val minutes = match.groupValues[1].toIntOrNull() ?: continue
            val seconds = match.groupValues[2].toIntOrNull() ?: continue
            if (minutes > maxMinutes || seconds > maxSeconds) continue
            val fraction = match.groupValues[3]
            val fractionMs = if (fraction.isEmpty()) {
                0L
            } else {
                fraction.toLong() * pow10(3 - fraction.length)
            }
            val text = match.groupValues[4].trim()
            if (text.isEmpty()) continue
            lines.add(LrcLine(startMs = (minutes * 60L + seconds) * 1000L + fractionMs, text = text))
        }
        return lines.sortedBy { it.startMs }
    }

    private fun pow10(exponent: Int): Long {
        var result = 1L
        repeat(exponent) { result *= 10L }
        return result
    }
}
