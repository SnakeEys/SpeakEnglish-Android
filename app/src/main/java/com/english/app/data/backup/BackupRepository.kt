package com.english.app.data.backup

import androidx.core.database.sqlite.transaction
import com.english.app.data.library.LibraryDatabase
import com.english.app.data.progress.SqliteArticleProgressStore
import com.english.app.data.progress.SqlitePracticeEventStore
import com.english.app.data.progress.SqliteSegmentCompletionStore
import com.english.app.data.progress.SqliteSegmentScoreStore
import com.english.app.data.wordbook.SqliteSavedWordStore
import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.SavedWord
import com.english.app.domain.model.SegmentCompletion
import com.english.app.domain.model.SegmentScore
import java.io.InputStream
import java.io.OutputStream

/** 导入被预检拒绝时抛出，携带具体失败原因供界面区分文案。 */
class BackupRejectedException(val problem: BackupProblem) : Exception(problem.name)

data class BackupCounts(
    val progress: Int,
    val scores: Int,
    val completions: Int,
    val events: Int,
    val words: Int = 0,
) {
    val total: Int get() = progress + scores + completions + events + words
}

enum class ImportStrategy { MERGE, OVERWRITE }

data class BackupImportOptions(
    val strategy: ImportStrategy,
    /** 练习事件为可选恢复项，默认关闭。 */
    val includeEvents: Boolean,
)

data class BackupExportSummary(val counts: BackupCounts)

data class BackupImportResult(
    val written: Int,
    val skipped: Int,
    val conflicts: Int,
    val orphans: Int,
    val unsupported: Int,
)

/**
 * 备份的落库编排：导出取四张用户表快照，导入做预检 + 单事务写入。
 *
 * 协议细节见 [BackupArchive]；裁决规则见 [BackupMergePolicy]。
 */
class BackupRepository(private val helper: LibraryDatabase) {

    private val progressStore = SqliteArticleProgressStore(helper)
    private val scoreStore = SqliteSegmentScoreStore(helper)
    private val completionStore = SqliteSegmentCompletionStore(helper)
    private val eventStore = SqlitePracticeEventStore(helper)
    private val savedWordStore = SqliteSavedWordStore(helper)

    fun snapshotCounts(): BackupCounts = BackupCounts(
        progress = countOf(LibraryDatabase.PROGRESS_TABLE_NAME),
        scores = countOf(LibraryDatabase.SEGMENT_SCORE_TABLE_NAME),
        completions = countOf(LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME),
        events = countOf(LibraryDatabase.PRACTICE_EVENT_TABLE_NAME),
        words = countOf(LibraryDatabase.SAVED_WORD_TABLE_NAME),
    )

    /**
     * 导出：只读事务内取快照，逐条写文件。任何一步失败都不留下可用的半包
     * （调用方负责删除写入中的目标文件）。
     */
    fun export(
        out: OutputStream,
        appVersionName: String,
        appVersionCode: Int,
        exportedAtMs: Long,
        onProgress: (done: Int, total: Int) -> Unit,
    ): BackupExportSummary {
        return helper.readableDatabase.transaction {
            val sections = BackupSections(
                progress = progressStore.loadAll(),
                scores = scoreStore.loadAll(),
                completions = completionStore.loadAll(),
                events = eventStore.loadAll(),
                words = savedWordStore.loadAll(),
            )
            BackupArchive.write(
                out = out,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                exportedAtMs = exportedAtMs,
                sections = sections,
                onProgress = onProgress,
            )
            BackupExportSummary(
                counts = BackupCounts(
                    progress = sections.progress.size,
                    scores = sections.scores.size,
                    completions = sections.completions.size,
                    events = sections.events.size,
                    words = sections.words.size,
                ),
            )
        }
    }

    /**
     * 导入：先整体预检，再在单个事务内应用；预检失败或任一条写失败都会回滚。
     *
     * [source] 每次调用重新打开输入流：预检与写入各读一遍，避免把整包留在内存里。
     */
    fun import(
        source: () -> InputStream,
        options: BackupImportOptions,
        onProgress: (done: Int, total: Int) -> Unit,
    ): BackupImportResult {
        val precheck = BackupArchive.read(source(), visitor = null)
        val header = when (precheck) {
            is BackupReadOutcome.Ok -> precheck.header
            is BackupReadOutcome.Failed -> throw BackupRejectedException(precheck.problem)
        }
        var unsupported = (precheck as BackupReadOutcome.Ok).unsupported

        val db = helper.writableDatabase
        return db.transaction {
            val merge = options.strategy == ImportStrategy.MERGE
            if (!merge) {
                db.delete(LibraryDatabase.PROGRESS_TABLE_NAME, null, null)
                db.delete(LibraryDatabase.SEGMENT_SCORE_TABLE_NAME, null, null)
                db.delete(LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME, null, null)
                db.delete(LibraryDatabase.PRACTICE_EVENT_TABLE_NAME, null, null)
                db.delete(LibraryDatabase.SAVED_WORD_TABLE_NAME, null, null)
            }

            val knownArticleIds = loadLibraryIds()
            val localProgress = if (merge) progressStore.loadAll().associateBy { it.articleId } else emptyMap()
            val localScores = if (merge) {
                scoreStore.loadAll().associateBy { it.articleId to it.segmentIndex }
            } else {
                emptyMap()
            }
            val localCompletions = if (merge) {
                completionStore.loadAll().associateBy { it.articleId to it.segmentIndex }
            } else {
                emptyMap()
            }
            val eventKeys = if (merge) {
                eventStore.loadAll().mapTo(HashSet()) { BackupMergePolicy.eventKey(it) }
            } else {
                HashSet()
            }
            val localWords = if (merge) {
                savedWordStore.loadAll().associateBy { it.word }
            } else {
                emptyMap()
            }
            val orphanIds = LinkedHashSet<String>()

            var written = 0
            var skipped = 0
            var conflicts = 0

            val visitor = object : BackupVisitor {

                override fun onProgressRecord(record: ArticleProgress) {
                    collectOrphan(record.articleId, knownArticleIds, orphanIds)
                    val local = localProgress[record.articleId]
                    if (local == null) {
                        progressStore.upsert(record)
                        written += 1
                        return
                    }
                    conflicts += 1
                    val merged = BackupMergePolicy.mergeProgress(local, record)
                    if (merged == local) {
                        skipped += 1
                    } else {
                        progressStore.upsert(merged)
                        written += 1
                    }
                }

                override fun onScoreRecord(record: SegmentScore) {
                    collectOrphan(record.articleId, knownArticleIds, orphanIds)
                    val key = record.articleId to record.segmentIndex
                    val local = localScores[key]
                    if (local != null) conflicts += 1
                    if (BackupMergePolicy.shouldTakeRemoteScore(local, record)) {
                        scoreStore.save(record)
                        written += 1
                    } else {
                        skipped += 1
                    }
                }

                override fun onCompletionRecord(record: SegmentCompletion) {
                    collectOrphan(record.articleId, knownArticleIds, orphanIds)
                    val key = record.articleId to record.segmentIndex
                    val local = localCompletions[key]
                    if (local != null) conflicts += 1
                    val merged = BackupMergePolicy.mergeCompletion(local, record)
                    if (merged == local) {
                        skipped += 1
                    } else {
                        completionStore.markCompleted(merged)
                        written += 1
                    }
                }

                override fun onEventRecord(record: PracticeEvent) {
                    collectOrphan(record.articleId, knownArticleIds, orphanIds)
                    if (eventKeys.add(BackupMergePolicy.eventKey(record))) {
                        eventStore.append(record)
                        written += 1
                    } else {
                        skipped += 1
                    }
                }

                override fun onWordRecord(record: SavedWord) {
                    val key = record.word.lowercase()
                    val normalized = record.copy(word = key)
                    val local = localWords[key]
                    if (local != null) conflicts += 1
                    val merged = BackupMergePolicy.mergeSavedWord(local, normalized)
                    if (merged == local) {
                        skipped += 1
                    } else {
                        savedWordStore.upsert(merged)
                        written += 1
                    }
                }
            }

            val applied = BackupArchive.read(
                input = source(),
                visitor = visitor,
                includeEvents = options.includeEvents,
                progressTotal = header.totalRecords,
                onProgress = onProgress,
            )
            when (applied) {
                is BackupReadOutcome.Failed -> throw BackupRejectedException(applied.problem)
                is BackupReadOutcome.Ok -> unsupported += applied.unsupported
            }

            BackupImportResult(
                written = written,
                skipped = skipped,
                conflicts = conflicts,
                orphans = orphanIds.size,
                unsupported = unsupported,
            )
        }
    }

    private fun collectOrphan(
        articleId: String,
        known: Set<String>,
        orphans: MutableSet<String>,
    ) {
        if (articleId !in known) orphans += articleId
    }

    private fun loadLibraryIds(): Set<String> {
        val ids = HashSet<String>()
        helper.readableDatabase.rawQuery(
            "SELECT id FROM ${LibraryDatabase.TABLE_NAME}",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                ids += cursor.getString(0)
            }
        }
        return ids
    }

    private fun countOf(table: String): Int {
        helper.readableDatabase.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }
}