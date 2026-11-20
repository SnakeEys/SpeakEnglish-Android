package com.english.app.data.progress

import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView
import com.google.gson.JsonParser

/**
 * `segment_scores.words_json` 的编解码。
 *
 * 落盘只存词与分数（`[{"w":"hello","s":88}]`），档位由分数推导，
 * 避免阈值调整后旧数据出现「分数与档位不一致」。
 */
object SegmentScoreCodec {

    private const val KEY_WORD = "w"
    private const val KEY_SCORE = "s"

    fun encodeWords(words: List<WordScoreView>): String {
        val array = words.fold(com.google.gson.JsonArray()) { acc, word ->
            acc.add(
                com.google.gson.JsonObject().apply {
                    addProperty(KEY_WORD, word.word)
                    addProperty(KEY_SCORE, word.score)
                },
            )
            acc
        }
        return array.toString()
    }

    fun decodeWords(json: String): List<WordScoreView> =
        JsonParser.parseString(json).asJsonArray.map { element ->
            val obj = element.asJsonObject
            val score = obj.get(KEY_SCORE).asInt
            WordScoreView(obj.get(KEY_WORD).asString, score, bandOf(score))
        }

    fun bandOf(score: Int): ScoreBand = ScoreBand.of(score)
}
