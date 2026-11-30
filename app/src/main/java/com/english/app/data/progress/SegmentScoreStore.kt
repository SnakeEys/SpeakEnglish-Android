package com.english.app.data.progress

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.SegmentScore

/** 句子评测存档的读写口。 */
interface SegmentScoreStore {

    fun get(articleId: String, segmentIndex: Int): SegmentScore?

    fun loadForArticle(articleId: String): List<SegmentScore>

    /** 全表快照，供数据导出使用。 */
    fun loadAll(): List<SegmentScore>

    fun save(score: SegmentScore)
}

/**
 * `segment_scores` 的 SQLite 实现：主键 (article_id, segment_index)，重录即覆盖。
 *
 * `band` 列写入只为可读性；读回一律由 `sentence_score` 重新推导。
 */
class SqliteSegmentScoreStore(private val helper: LibraryDatabase) : SegmentScoreStore {

    override fun get(articleId: String, segmentIndex: Int): SegmentScore? {
        helper.readableDatabase.query(
            LibraryDatabase.SEGMENT_SCORE_TABLE_NAME,
            COLUMNS,
            "$COLUMN_ARTICLE_ID = ? AND $COLUMN_SEGMENT_INDEX = ?",
            arrayOf(articleId, segmentIndex.toString()),
            null,
            null,
            null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) readRow(cursor) else null
        }
    }

    override fun loadForArticle(articleId: String): List<SegmentScore> {
        val items = mutableListOf<SegmentScore>()
        helper.readableDatabase.query(
            LibraryDatabase.SEGMENT_SCORE_TABLE_NAME,
            COLUMNS,
            "$COLUMN_ARTICLE_ID = ?",
            arrayOf(articleId),
            null,
            null,
            "$COLUMN_SEGMENT_INDEX ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor)
            }
        }
        return items
    }

    override fun loadAll(): List<SegmentScore> {
        val items = mutableListOf<SegmentScore>()
        helper.readableDatabase.query(
            LibraryDatabase.SEGMENT_SCORE_TABLE_NAME,
            COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_ARTICLE_ID ASC, $COLUMN_SEGMENT_INDEX ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor)
            }
        }
        return items
    }

    override fun save(score: SegmentScore) {
        val values = ContentValues().apply {
            put(COLUMN_ARTICLE_ID, score.articleId)
            put(COLUMN_SEGMENT_INDEX, score.segmentIndex)
            put(COLUMN_SENTENCE_SCORE, score.sentenceScore)
            put(COLUMN_BAND, score.band.name)
            put(COLUMN_WORDS_JSON, SegmentScoreCodec.encodeWords(score.words))
            put(COLUMN_SCORED_AT_MS, score.scoredAtMs)
        }
        helper.writableDatabase.insertWithOnConflict(
            LibraryDatabase.SEGMENT_SCORE_TABLE_NAME,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private fun readRow(cursor: Cursor): SegmentScore {
        val sentenceScore = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SENTENCE_SCORE))
        return SegmentScore(
            articleId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ARTICLE_ID)),
            segmentIndex = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SEGMENT_INDEX)),
            sentenceScore = sentenceScore,
            band = SegmentScoreCodec.bandOf(sentenceScore),
            words = SegmentScoreCodec.decodeWords(
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_WORDS_JSON)),
            ),
            scoredAtMs = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_SCORED_AT_MS)),
        )
    }

    private companion object {
        const val COLUMN_ARTICLE_ID = "article_id"
        const val COLUMN_SEGMENT_INDEX = "segment_index"
        const val COLUMN_SENTENCE_SCORE = "sentence_score"
        const val COLUMN_BAND = "band"
        const val COLUMN_WORDS_JSON = "words_json"
        const val COLUMN_SCORED_AT_MS = "scored_at_ms"

        val COLUMNS = arrayOf(
            COLUMN_ARTICLE_ID,
            COLUMN_SEGMENT_INDEX,
            COLUMN_SENTENCE_SCORE,
            COLUMN_BAND,
            COLUMN_WORDS_JSON,
            COLUMN_SCORED_AT_MS,
        )
    }
}
