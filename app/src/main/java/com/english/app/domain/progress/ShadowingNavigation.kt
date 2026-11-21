package com.english.app.domain.progress

/** 跟读分段导航的索引规则：首段不可回退，末段「下一段」即完成。 */
object ShadowingNavigation {

    fun canGoPrevious(index: Int): Boolean = index > 0

    fun previousIndex(index: Int): Int = (index - 1).coerceAtLeast(0)

    fun isLast(index: Int, total: Int): Boolean = index == total - 1
}
