package com.english.app.domain.library

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.LibraryItem

object LibrarySorter {

    /** 稳定排序：未完成/未开始保持入参顺序，已完成的整体后移。 */
    fun sort(
        items: List<LibraryItem>,
        progress: Map<String, ArticleProgress>,
    ): List<LibraryItem> =
        items.sortedBy { if (progress[it.id]?.completed == true) 1 else 0 }
}
