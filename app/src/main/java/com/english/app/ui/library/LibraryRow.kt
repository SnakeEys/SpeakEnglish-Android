package com.english.app.ui.library

import com.english.app.domain.library.LibraryTitle
import com.english.app.domain.model.LibraryItem

/** 列表展示行：标题已剥离，副标题只取 category。 */
data class LibraryRow(
    val item: LibraryItem,
    val displayTitle: String,
    val subtitle: String,
    val followable: Boolean,
)

object LibraryRowMapper {
    fun from(item: LibraryItem): LibraryRow = LibraryRow(
        item = item,
        displayTitle = LibraryTitle.displayTitle(item.title),
        subtitle = item.category,
        followable = item.lrcUrl != null,
    )
}
