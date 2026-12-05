package com.english.app.domain.pronunciation

/**
 * 评分参考文本的归一化结果项。[display] 是原文 token（展示用，绝不改写原句），
 * [spoken] 是交给 G2P 的读音文本（数字/日期/邮箱/缩写展开后可能含多个词）。
 */
data class ScoringToken(
    val display: String,
    val spoken: String,
    val spanStart: Int,
    val spanEnd: Int,
)

data class ScoringText(val tokens: List<ScoringToken>)

/**
 * 把文章原句转成「可用于评分的 token 序列」，同时保留 token→原文 span 回映。
 *
 * 规则（VOA 常见读法，不做完整 NLP）：
 * - 剥掉 HTML 标签、URL；纯标点不产生 token；
 * - 4 位年份按 1900/2000 分段读：`1999`→`nineteen ninety nine`、`2024`→`twenty twenty four`、
 *   `1900`→`nineteen hundred`、`2008`→`two thousand eight`；
 * - 月份后的 1–31 日按序数读：`December 4, 2024` 的 `4`→`fourth`；
 * - 邮箱 `you@example.com`→`you at example dot com`；
 * - 2–5 个全大写字母的缩写逐字母读：`VOA`→`V O A`；
 * - 其余 token 原样交给 eSpeak（它自带数字展开）。
 */
object TextNormalizer {

    private val HTML_TAG = Regex("<[^>]{1,200}>")
    private val URL = Regex("(?:https?://|www\\.)\\S+", RegexOption.IGNORE_CASE)
    private val WORD = Regex("[A-Za-z0-9](?:[A-Za-z0-9'’@._+-]*[A-Za-z0-9])?")
    private const val MARKDOWN_EDGES = "*_#`~[]>"

    private val MONTHS = setOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )

    /** 点号缩写（`a.m`、`U.S.A`）：逐字母读，避免点号进入 G2P 输入。 */
    private val DOTTED_ABBREVIATION = Regex("(?:[A-Za-z]\\.)+[A-Za-z]")

    private val ONES = listOf(
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen",
    )
    private val TENS = listOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety",
    )
    private val ORDINALS = listOf(
        "", "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth",
        "ninth", "tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth",
        "sixteenth", "seventeenth", "eighteenth", "nineteenth", "twentieth",
        "twenty first", "twenty second", "twenty third", "twenty fourth", "twenty fifth",
        "twenty sixth", "twenty seventh", "twenty eighth", "twenty ninth", "thirtieth",
        "thirty first",
    )

    fun normalizeForScoring(raw: String): ScoringText {
        if (raw.isEmpty()) return ScoringText(emptyList())
        val masked = mask(raw)
        val matches = WORD.findAll(masked).map { m ->
            trimMarkdown(raw, m.range.first, m.range.last + 1)
        }.filter { it.first < it.second }.toList()
        val tokens = ArrayList<ScoringToken>(matches.size)
        for (i in matches.indices) {
            val (start, end) = matches[i]
            val display = raw.substring(start, end)
            val spoken = spokenOf(
                display = display,
                previous = matches.getOrNull(i - 1)?.let { raw.substring(it.first, it.second) },
                next = matches.getOrNull(i + 1)?.let { raw.substring(it.first, it.second) },
            ) ?: continue
            tokens += ScoringToken(display, spoken, start, end)
        }
        return ScoringText(tokens)
    }

    /** HTML/URL 区域替换为等长空格，保持 span 不变。 */
    private fun mask(raw: String): String {
        val chars = raw.toCharArray()
        for (regex in listOf(HTML_TAG, URL)) {
            for (m in regex.findAll(raw)) {
                for (i in m.range) {
                    if (chars[i] != '\n' && chars[i] != '\r') chars[i] = ' '
                }
            }
        }
        return String(chars)
    }

    private fun trimMarkdown(raw: String, from: Int, to: Int): Pair<Int, Int> {
        var start = from
        var end = to
        while (start < end && raw[start] in MARKDOWN_EDGES) start++
        while (end > start && raw[end - 1] in MARKDOWN_EDGES) end--
        return start to end
    }

    private fun spokenOf(display: String, previous: String?, next: String?): String? {
        if (display.isEmpty()) return null
        val lower = display.lowercase()
        if (display.contains('@')) return emailSpoken(display)
        if (display.all { it.isDigit() }) {
            val value = display.toIntOrNull() ?: return null
            if (isYear(display, value)) return yearSpoken(value)
            if (value in 1..31 && previous?.lowercase() in MONTHS && next?.let(::isFourDigitYear) == true) {
                return ORDINALS[value]
            }
            return display
        }
        if (display.length in 2..5 && display.all { it in 'A'..'Z' }) {
            return display.toCharArray().joinToString(" ")
        }
        if (DOTTED_ABBREVIATION.matches(display)) {
            return display.filter { it != '.' }.map { it.lowercase() }.joinToString(" ")
        }
        return lower
    }

    private fun isYear(digits: String, value: Int): Boolean =
        digits.length == 4 && value in 1000..2099

    private fun isFourDigitYear(token: String): Boolean =
        token.length == 4 && token.all { it.isDigit() } && token.toInt() in 1000..2099

    private fun yearSpoken(year: Int): String {
        if (year in 2000..2009) {
            val rest = year - 2000
            return if (rest == 0) "two thousand" else "two thousand ${ONES[rest]}"
        }
        val century = year / 100
        val rest = year % 100
        val head = when {
            century == 20 -> "twenty"
            century == 19 -> "nineteen"
            century == 18 -> "eighteen"
            century == 17 -> "seventeen"
            century == 16 -> "sixteen"
            century == 15 -> "fifteen"
            century == 14 -> "fourteen"
            century == 13 -> "thirteen"
            century == 12 -> "twelve"
            century == 11 -> "eleven"
            century == 10 -> "ten"
            else -> numberSpoken(century)
        }
        if (rest == 0) return "$head hundred"
        return "$head ${numberSpoken(rest)}"
    }

    private fun numberSpoken(value: Int): String {
        if (value < 20) return ONES[value]
        val tens = value / 10
        val ones = value % 10
        return if (ones == 0) TENS[tens] else "${TENS[tens]} ${ONES[ones]}"
    }

    private fun emailSpoken(token: String): String = token
        .replace("@", " at ")
        .replace(".", " dot ")
        .replace("-", " dash ")
        .replace("_", " underscore ")
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { it.lowercase() }
}