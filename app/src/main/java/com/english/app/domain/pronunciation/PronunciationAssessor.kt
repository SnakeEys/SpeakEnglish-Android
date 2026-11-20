package com.english.app.domain.pronunciation

/**
 * 评测编排：VAD 裁剪 → 声学后验 → CTC 对齐 → GOP 打分。
 *
 * 与 `pipeline.py` 的 `assess` / `assess_word` / `assess_sentence` 一一对应；
 * 两个口音的 `best` 取较高分，都无效时透传 `en-gb` 的失败原因。
 */
class PronunciationAssessor(
    private val vad: SileroVad,
    private val acoustic: Wav2Vec2Session,
    private val aligner: CtcAligner,
    private val phoneToIndex: Map<String, Int>,
    private val phonemes: PhonemeProvider,
    val modelVersion: String,
    private val clock: () -> Long = { System.nanoTime() },
) {

    /** 最近一次评测的分段耗时（毫秒），供探针页展示。 */
    data class Timings(val vadMs: Long, val inferenceMs: Long, val alignMs: Long) {
        val totalMs: Long get() = vadMs + inferenceMs + alignMs
    }

    var lastTimings: Timings = Timings(0, 0, 0)
        private set

    /** 最近一次裁剪的起点样本（诊断用，便于与 PC 参考实现逐样本对齐）。 */
    var lastTrimStartSample: Int = 0
        private set

    /** 最近一次广播推理的逐帧后验（诊断用：探针页会与 PC 参考结果逐帧对比）。 */
    var lastLogPost: Array<FloatArray>? = null
        private set

    fun assessWordBoth(audio: FloatArray, word: String): WordResult {
        val key = word.lowercase().trim()
        val enGb = assessWord(audio, key, Accent.EnGb)
        val enUs = assessWord(audio, key, Accent.EnUs)
        return WordResult(key, enGb, enUs, bestOf(enGb, enUs), failureReason(enGb, enUs))
    }

    fun assessSentenceBoth(audio: FloatArray, text: String): SentenceResult {
        val words = text.lowercase().split(WHITESPACE).filter { it.isNotEmpty() }
        require(words.isNotEmpty()) { "参考文本为空" }
        val reference = Reference(
            words = words,
            spellings = mapOf(
                Accent.EnGb to words.map { phonemes.phones(it, Accent.EnGb) },
                Accent.EnUs to words.map { phonemes.phones(it, Accent.EnUs) },
            ),
        )
        val trimmed = trim(audio)
        if (trimmed == null) {
            return SentenceResult(
                text,
                AccentResult.Invalid(reasonFromLastTrim!!),
                AccentResult.Invalid(reasonFromLastTrim!!),
                null,
                reasonFromLastTrim,
            )
        }
        val vadMs = lastTrimMs
        val start = clock()
        val logPost = acoustic.logPosteriors(trimmed.audio)
        lastLogPost = logPost
        val inferenceMs = (clock() - start) / 1_000_000
        val alignStart = clock()
        val enGb = sentenceForAccent(logPost, trimmed.speechSeconds, reference, Accent.EnGb)
        val enUs = sentenceForAccent(logPost, trimmed.speechSeconds, reference, Accent.EnUs)
        lastTimings = Timings(vadMs, inferenceMs, (clock() - alignStart) / 1_000_000)
        return SentenceResult(text, enGb, enUs, bestOf(enGb, enUs), failureReason(enGb, enUs))
    }

    fun assessWord(audio: FloatArray, word: String, accent: Accent): AccentResult {
        val phones = phonemes.phones(word, accent)
        val trimmed = trim(audio) ?: return AccentResult.Invalid(reasonFromLastTrim!!)
        val vadMs = lastTrimMs
        val start = clock()
        val logPost = acoustic.logPosteriors(trimmed.audio)
        lastLogPost = logPost
        val inferenceMs = (clock() - start) / 1_000_000
        val alignStart = clock()
        val result = try {
            wordForAccent(logPost, trimmed.speechSeconds, phones)
        } catch (e: AlignmentException) {
            AccentResult.Invalid(e.message ?: "对齐失败")
        }
        lastTimings = Timings(vadMs, inferenceMs, (clock() - alignStart) / 1_000_000)
        return result
    }

    private class Trimmed(val audio: FloatArray, val speechSeconds: Double)

    private class Reference(
        val words: List<String>,
        val spellings: Map<Accent, List<List<String>>>,
    )

    private var reasonFromLastTrim: String? = null
    private var lastTrimMs: Long = 0

    private fun trim(audio: FloatArray): Trimmed? {
        val start = clock()
        val probabilities = vad.speechProbabilities(audio)
        val trim = SilenceTrimmer.trim(audio, probabilities)
        lastTrimMs = (clock() - start) / 1_000_000
        lastTrimStartSample = trim.startSample
        return if (trim.valid) {
            reasonFromLastTrim = null
            Trimmed(trim.audio, trim.speechSeconds)
        } else {
            reasonFromLastTrim = tooShortReason(trim.speechSeconds)
            null
        }
    }

    private fun wordForAccent(
        logPost: Array<FloatArray>,
        speechSeconds: Double,
        phones: List<String>,
    ): AccentResult {
        val aligned = aligner.align(logPost, phones)
        val scored = scorePhones(logPost, phones, aligned)
        return AccentResult.Valid(
            speechSeconds = speechSeconds,
            phones = scored.scores,
            wordScore = HalfEven.roundInt(PhoneScorer.to100(scored.rawGops.average())),
            alignScore = aligned.score,
        )
    }

    private fun sentenceForAccent(
        logPost: Array<FloatArray>,
        speechSeconds: Double,
        reference: Reference,
        accent: Accent,
    ): AccentResult {
        val perWord = reference.spellings.getValue(accent)
        val sequence = ArrayList<String>()
        val spans = ArrayList<IntRange>()
        for (phones in perWord) {
            spans.add(sequence.size until sequence.size + phones.size)
            sequence.addAll(phones)
        }
        val aligned = aligner.align(logPost, sequence)
        val scored = scorePhones(logPost, sequence, aligned)
        val words = perWord.indices.map { i ->
            val span = spans[i]
            val wordPhones = scored.scores.subList(span.first, span.last + 1)
            val first = wordPhones.first().frames
            val last = wordPhones.last().frames
            val frames = if (first.isNotEmpty() && last.isNotEmpty()) {
                listOf(first.first(), last.last())
            } else {
                emptyList()
            }
            val wordGops = scored.rawGops.copyOfRange(span.first, span.last + 1)
            WordScore(
                word = reference.words[i],
                score = HalfEven.roundInt(PhoneScorer.to100(wordGops.average())),
                frames = frames,
                phones = wordPhones,
            )
        }
        return AccentResult.ValidSentence(
            speechSeconds = speechSeconds,
            words = words,
            sentenceScore = HalfEven.roundInt(PhoneScorer.to100(scored.rawGops.average())),
            alignScore = aligned.score,
        )
    }

    private class Scored(val scores: List<PhoneScore>, val rawGops: DoubleArray)

    private fun scorePhones(
        logPost: Array<FloatArray>,
        phones: List<String>,
        aligned: AlignResult,
    ): Scored {
        val raw = DoubleArray(phones.size)
        val scores = phones.mapIndexed { k, phone ->
            val index = phoneToIndex[phone] ?: throw MissingPhonemeException(phone)
            val frames = aligned.framesPerPhone[k]
            val gop = if (frames.isEmpty()) {
                PronunciationConstants.EMPTY_FRAMES_GOP
            } else {
                var sum = 0.0
                for (t in frames) sum += logPost[t][index].toDouble()
                sum / frames.size
            }
            raw[k] = gop
            PhoneScore(
                phone = phone,
                gop = HalfEven.round3(gop),
                score = PhoneScorer.score(gop),
                label = PhoneScorer.label(gop),
                frames = frames,
            )
        }
        return Scored(scores, raw)
    }

    private fun tooShortReason(speechSeconds: Double): String =
        "有效语音过短(" + String.format(java.util.Locale.US, "%.2f", speechSeconds) + "s)"

    private fun bestOf(enGb: AccentResult, enUs: AccentResult): Int? {
        val scores = listOf(enGb, enUs).mapNotNull { r ->
            when (r) {
                is AccentResult.Valid -> r.wordScore
                is AccentResult.ValidSentence -> r.sentenceScore
                is AccentResult.Invalid -> null
            }
        }
        return scores.maxOrNull()
    }

    private fun failureReason(enGb: AccentResult, enUs: AccentResult): String? {
        if (enGb.isValid || enUs.isValid) return null
        return (enGb as? AccentResult.Invalid)?.reason ?: DEFAULT_FAILURE_REASON
    }

    companion object {
        private val WHITESPACE = Regex("\\s+")
        const val DEFAULT_FAILURE_REASON = "评测失败: 有效语音过短"
    }
}
