package com.english.app.domain.model

/** 跟读页的数据来源：本地课程资源或远程内容库条目。 */
sealed interface ShadowingSource {
    data class AssetLesson(val lessonId: String) : ShadowingSource
    data class RemoteItem(val itemId: String) : ShadowingSource
}
