package com.english.app.data.library

import com.english.app.domain.model.LibraryItem

/** 内容库纯函数分页与筛选，UI 与 ViewModel 共用。 */
object LibraryPaging {
    const val PAGE_SIZE = 20

    /** [category] 为 null 表示全部，保持原顺序。 */
    fun filter(items: List<LibraryItem>, category: String?): List<LibraryItem> {
        if (category == null) return items
        return items.filter { it.category == category }
    }

    /** 返回前 [pageCount] 页，页数 <= 0 时为空。 */
    fun page(items: List<LibraryItem>, pageCount: Int): List<LibraryItem> {
        if (pageCount <= 0) return emptyList()
        return items.take(pageCount * PAGE_SIZE)
    }
}
