package com.english.app.domain.progress

import com.english.app.domain.model.ArticleProgress

/** 最近练习时间倒序，同毫秒按 article_id 升序，保证结果稳定。 */
val latestFirst: Comparator<ArticleProgress> =
    compareByDescending<ArticleProgress> { it.lastPracticedAtMs }.thenBy { it.articleId }

/** 「最近跟读」：最近练习时间最大的未完成记录，无未完成记录时为 null。 */
fun latestInProgress(all: Collection<ArticleProgress>): ArticleProgress? =
    all.filter { !it.completed }.minWithOrNull(latestFirst)
