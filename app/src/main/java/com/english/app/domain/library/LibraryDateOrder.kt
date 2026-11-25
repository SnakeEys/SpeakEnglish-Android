package com.english.app.domain.library

import com.english.app.domain.model.LibraryItem

/** 首页列表排序：严格按内容日期倒序；同日期保持入参相对顺序，不设次级键。 */
object LibraryDateOrder {

    fun byDateDesc(items: List<LibraryItem>): List<LibraryItem> =
        items.sortedByDescending { it.date }
}
