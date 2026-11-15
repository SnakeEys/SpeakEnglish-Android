package com.english.app.data.net

import java.nio.charset.StandardCharsets

/** 把网络 URL 的路径部分做百分号编码，供 MediaPlayer / HttpURLConnection 使用。 */
object RemoteUrl {
    private const val SAFE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~!$&()*+,;=:@/"
    private const val HEX = "0123456789ABCDEF"

    /**
     * 保留 scheme、authority、`/`、query 与 fragment 分隔符，只编码路径中不在安全集内的字符。
     *
     * 已编码的 `%XX` 序列原样保留，保证重复调用结果稳定；无 `://` 或无路径时原样返回。
     */
    fun encoded(url: String): String {
        val authorityStart = url.indexOf("://").takeIf { it >= 0 }?.plus(3) ?: return url
        val pathStart = url.indexOf('/', authorityStart)
        if (pathStart < 0) return url

        val queryStart = url.indexOf('?', pathStart).takeIf { it >= 0 } ?: url.length
        val fragmentStart = url.indexOf('#', pathStart).takeIf { it >= 0 } ?: url.length
        val pathEnd = minOf(queryStart, fragmentStart)

        val result = StringBuilder(url.length + 8)
        result.append(url, 0, pathStart)
        var index = pathStart
        while (index < pathEnd) {
            val char = url[index]
            if (char == '%' && index + 2 < pathEnd &&
                isHex(url[index + 1]) && isHex(url[index + 2])
            ) {
                result.append(url, index, index + 3)
                index += 3
                continue
            }
            if (SAFE.indexOf(char) >= 0) {
                result.append(char)
            } else {
                val length = if (Character.isHighSurrogate(char) &&
                    index + 1 < pathEnd && Character.isLowSurrogate(url[index + 1])
                ) {
                    2
                } else {
                    1
                }
                val text = url.substring(index, index + length)
                index += length
                for (byte in text.toByteArray(StandardCharsets.UTF_8)) {
                    val value = byte.toInt() and 0xFF
                    result.append('%')
                    result.append(HEX[value shr 4])
                    result.append(HEX[value and 0x0F])
                }
                continue
            }
            index += 1
        }
        result.append(url, pathEnd, url.length)
        return result.toString()
    }

    private fun isHex(char: Char): Boolean {
        return char in '0'..'9' || char in 'a'..'f' || char in 'A'..'F'
    }
}
