package com.english.app.ui.detail

/**
 * LRC 高亮跟随策略（纯逻辑，无 Android 依赖）。
 *
 * 高亮行仍在视口中央带内时不滚动；越出中央带后返回一个让该行回到视口中心的滚动偏移。
 * 中央带半高 = 视口高度 × [CENTER_BAND_FRACTION]，即只有高亮行移到靠上/靠下区域时才校正阅读位置。
 */
object LrcScrollPolicy {

    /** 中央带的半高占视口高度的比例：视口中央 ±1/3 内不滚动。 */
    const val CENTER_BAND_FRACTION = 1f / 3f

    /**
     * @param lineTop 高亮行相对滚动内容顶部的偏移
     * @param lineHeight 高亮行高度
     * @param scrollY 当前滚动偏移
     * @param viewportHeight 可视区高度
     * @param contentHeight 滚动内容总高度
     * @return 目标滚动偏移；`null` 表示高亮行仍在中央带内，无需滚动
     */
    fun targetScroll(
        lineTop: Int,
        lineHeight: Int,
        scrollY: Int,
        viewportHeight: Int,
        contentHeight: Int,
    ): Int? {
        if (viewportHeight <= 0 || lineHeight <= 0) return null
        val lineCenterInViewport = lineTop + lineHeight / 2f - scrollY
        val viewportCenter = viewportHeight / 2f
        val bandHalfHeight = viewportHeight * CENTER_BAND_FRACTION
        if (kotlin.math.abs(lineCenterInViewport - viewportCenter) <= bandHalfHeight) return null
        val target = (lineTop - (viewportHeight - lineHeight) / 2f).toInt()
        val maxScroll = (contentHeight - viewportHeight).coerceAtLeast(0)
        return target.coerceIn(0, maxScroll)
    }
}
