package com.english.app.domain.library

/** 把远程 title 转成列表展示标题：去日期前缀与 `[category]` 段，其余字符原样保留。 */
object LibraryTitle {
    private val DATE_PREFIX = Regex("""^\d{4}-\d{2}-\d{2}\s+""")

    fun displayTitle(raw: String): String {
        var text = raw.trim()
        text = DATE_PREFIX.replace(text, "")
        if (text.startsWith("[")) {
            val end = text.indexOf(']')
            if (end > 0) text = text.substring(end + 1)
        }
        text = text.trim()
        return text.ifEmpty { raw.trim() }
    }
}
