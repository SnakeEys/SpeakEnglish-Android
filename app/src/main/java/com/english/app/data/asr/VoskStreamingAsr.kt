package com.english.app.data.asr

import android.util.Log
import com.english.app.domain.pronunciation.WordTokenizer
import com.english.app.domain.shadowing.streaming.AsrResult
import com.english.app.domain.shadowing.streaming.AsrWord
import com.english.app.domain.shadowing.streaming.StreamingAsr
import java.io.File
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer

/** Vosk 首版流式识别：参考句语法约束 + 词级置信度（partial/final 都产出词）。 */
class VoskStreamingAsr(modelDir: File, referenceText: String) : StreamingAsr {

    private val model: Model = Model(modelDir.absolutePath)
    private val recognizer: Recognizer = Recognizer(model, SAMPLE_RATE.toFloat()).apply {
        setWords(true)
        setPartialWords(true)
        setGrammar("[\"${grammarPhrase(referenceText)}\", \"[unk]\"]")
    }
    private var lastPartialText: String = ""

    override fun accept(samples: ShortArray, length: Int): List<AsrResult> {
        if (length <= 0) return emptyList()
        val results = ArrayList<AsrResult>(2)
        val endpoint = recognizer.acceptWaveForm(samples, length)
        if (endpoint) {
            val json = recognizer.result
            Log.i(TAG, "final text=${JSONObject(json).optString("text")}")
            parse(json, isFinal = true)?.let { results += it }
        }
        val partialJson = recognizer.partialResult
        if (partialJson.isNotBlank()) {
            val partialText = JSONObject(partialJson).optString("partial")
            if (partialText.isNotBlank() && partialText != lastPartialText) {
                lastPartialText = partialText
                parse(partialJson, isFinal = false)?.let { results += it }
            }
        }
        return results
    }

    override fun finish(): List<AsrResult> {
        val json = recognizer.finalResult
        return parse(json, isFinal = true)?.let { listOf(it) } ?: emptyList()
    }

    override fun close() {
        try {
            recognizer.close()
        } catch (_: Exception) {
        }
        try {
            model.close()
        } catch (_: Exception) {
        }
    }

    private fun parse(json: String, isFinal: Boolean): AsrResult? {
        if (json.isBlank()) return null
        val obj = try {
            JSONObject(json)
        } catch (_: Exception) {
            return null
        }
        val array = obj.optJSONArray(if (isFinal) "result" else "partial_result")
        val display = if (isFinal) obj.optString("text") else obj.optString("partial")
        val words = ArrayList<AsrWord>()
        if (array != null) {
            for (i in 0 until array.length()) {
                val w = array.optJSONObject(i) ?: continue
                val word = w.optString("word", w.optString("text", ""))
                if (word.isBlank()) continue
                val confidence = if (w.has("conf")) w.optDouble("conf", 1.0).toFloat() else null
                words += AsrWord(word, confidence)
            }
        } else if (display.isNotBlank()) {
            for (part in display.split(WHITESPACE)) {
                if (part.isNotBlank()) words += AsrWord(part, null)
            }
        }
        return AsrResult(words = words, displayText = display, isFinal = isFinal)
    }

    private fun grammarPhrase(text: String): String =
        WordTokenizer.tokenize(text).joinToString(" ") { token ->
            PART.findAll(token.word.lowercase()).joinToString(" ") { it.value }
        }

    private companion object {
        const val TAG = "VoskAsr"
        const val SAMPLE_RATE = 16_000
        val PART = Regex("[a-z0-9']+")
        val WHITESPACE = Regex("\\s+")
    }
}
