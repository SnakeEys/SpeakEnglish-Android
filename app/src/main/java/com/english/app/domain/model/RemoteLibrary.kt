package com.english.app.domain.model

/** 远程内容库根级类目声明；仅用于解析校验与诊断，不驱动筛选项。 */
data class LibraryCategory(val name: String, val count: Int)

/** 远程内容库中的一条内容；跟读文本可缺失。 */
data class LibraryItem(
    val id: String,
    val title: String,
    val date: String,
    val category: String,
    val categoryCn: String,
    val sourcePage: String,
    val mp3Url: String,
    val txtUrl: String?,
    val lrcUrl: String?,
)

enum class LibraryDiagnostic { COUNT_MISMATCH, DUPLICATE_ID }

/** 内容库快照：一次 library.json 解析结果。 */
data class LibrarySnapshot(
    val updatedAt: String,
    val count: Int,
    val categories: List<LibraryCategory>,
    val items: List<LibraryItem>,
    val skippedItemCount: Int,
    val diagnostics: Set<LibraryDiagnostic>,
)
