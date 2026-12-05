package com.english.app.domain.pronunciation

/** 录音前的可评性预检查结果。[failure] 非空表示整句不可评。 */
data class SentencePrecheck(
    val scoreableWords: Int,
    val skippedWords: Int,
    val failure: InvalidReason?,
) {
    val ok: Boolean get() = failure == null
}

/**
 * 评测编排：VAD 裁剪 → 声学后验 → CTC 对齐 → GOP 打分。
 *
 * 与 `pipeline.py` 的 `assess` / `assess_word` / `assess_sentence` 一一对应；
 * 两个口音的 `best` 取较高分。任一测试集音素缺失只跳过该词，全部词不可评时
 * 透传具体失败原因（G2P/对齐/文本不支持/未知），不再统一塌缩为 UNKNOWN。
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
        val enGb = safeAssessWord(audio, key, Accent.EnGb)
        val enUs = safeAssessWord(audio, key, Accent.EnUs)
        return WordResult(key, enGb, enUs, bestOf(enGb, enUs), failureReason(enGb, enUs))
    }

    fun assessSentenceBoth(audio: FloatArray, text: String): SentenceResult {
        val scoring = TextNormalizer.normalizeForScoring(text)
        if (scoring.tokens.isEmpty()) {
            val invalid = AccentResult.Invalid(REASON_UNSUPPORTED_TEXT)
            return SentenceResult(text, invalid, invalid, null, REASON_UNSUPPORTED_TEXT)
        }
        val words = scoring.tokens.map { it.display }
        val displaySpans = scoring.tokens.map { it.spanStart until it.spanEnd }
        val fetchFailures = HashMap<Accent, String>()
        val vocab = phoneToIndex.keys
        val spellings = Accent.entries.associateWith { accent ->
            scoring.tokens.map { token ->
                try {
                    val plainWord = token.spoken == token.display.lowercase()
                    token.spoken.split(WHITESPACE).filter { it.isNotEmpty() }
                        .flatMap { word ->
                            val weak = if (plainWord) WeakForms.weakFormOf(word, vocab) else null
                            weak ?: phonemes.phones(word, accent)
                        }
                } catch (e: Exception) {
                    fetchFailures.putIfAbsent(accent, reasonOf(e))
                    null
                }
            }
        }
        val reference = Reference(
            words = words,
            spellings = spellings,
            displaySpans = displaySpans,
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
        val enGb = sentenceForAccent(
            logPost, trimmed.speechSeconds, reference, Accent.EnGb, fetchFailures[Accent.EnGb],
        )
        val enUs = sentenceForAccent(
            logPost, trimmed.speechSeconds, reference, Accent.EnUs, fetchFailures[Accent.EnUs],
        )
        lastTimings = Timings(vadMs, inferenceMs, (clock() - alignStart) / 1_000_000)
        return SentenceResult(text, enGb, enUs, bestOf(enGb, enUs), failureReason(enGb, enUs))
    }

    fun assessWord(audio: FloatArray, word: String, accent: Accent): AccentResult {
        val phones = try {
            phonemes.phones(word, accent)
        } catch (e: Exception) {
            return AccentResult.Invalid(reasonOf(e))
        }
        val trimmed = trim(audio) ?: return AccentResult.Invalid(reasonFromLastTrim!!)
        val vadMs = lastTrimMs
        val start = clock()
        val logPost = acoustic.logPosteriors(trimmed.audio)
        lastLogPost = logPost
        val inferenceMs = (clock() - start) / 1_000_000
        val alignStart = clock()
        val result = try {
            wordForAccent(logPost, trimmed.speechSeconds, phones)
        } catch (e: Exception) {
            AccentResult.Invalid(reasonOf(e))
        }
        lastTimings = Timings(vadMs, inferenceMs, (clock() - alignStart) / 1_000_000)
        return result
    }

    /** 单词评测的容错包装：单词语料异常只影响该词，不向上抛。 */
    private fun safeAssessWord(audio: FloatArray, word: String, accent: Accent): AccentResult =
        try {
            assessWord(audio, word, accent)
        } catch (e: Exception) {
            AccentResult.Invalid(reasonOf(e))
        }

    /**
     * 只做 G2P 的预检查：进入选段时在录音前暴露不可评文本。
     * 逐个 token 尝试英音参考（弱读表优先生效），全部失败才判定整句不可评。
     */
    fun precheck(text: String): SentencePrecheck {
        val scoring = TextNormalizer.normalizeForScoring(text)
        if (scoring.tokens.isEmpty()) {
            return SentencePrecheck(0, 0, InvalidReason.UNSUPPORTED_TEXT)
        }
        val vocab = phoneToIndex.keys
        var scoreable = 0
        var failed = 0
        var firstFailure: InvalidReason? = null
        for (token in scoring.tokens) {
            val plainWord = token.spoken == token.display.lowercase()
            val phones = try {
                val sequence = token.spoken.split(WHITESPACE).filter { it.isNotEmpty() }
                    .flatMap { word ->
                        val weak = if (plainWord) WeakForms.weakFormOf(word, vocab) else null
                        weak ?: phonemes.phones(word, Accent.EnGb)
                    }
                if (sequence.isEmpty()) throw IllegalStateException("空音素序列")
                sequence
            } catch (e: Exception) {
                failed++
                if (firstFailure == null) firstFailure = SentenceNormalizer.classify(reasonOf(e))
                continue
            }
            if (phones.isNotEmpty()) scoreable++
        }
        return if (scoreable == 0) {
            SentencePrecheck(0, failed, firstFailure ?: InvalidReason.UNKNOWN)
        } else {
            SentencePrecheck(scoreable, failed, null)
        }
    }

    /** 启动自检：固定词/数字/邮箱必须都能生成 vocab 内的音素序列。 */
    fun selfCheck(): Boolean = SELF_CHECK_SAMPLES.all { sample -> precheck(sample).ok }

    /** 单词音标（弱读表优先、失败回退强读）；不可生成时返回空列表。 */
    fun wordPhones(word: String, accent: Accent): List<String> {
        val key = word.lowercase()
        return try {
            WeakForms.weakFormOf(key, phoneToIndex.keys) ?: phonemes.phones(key, accent)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private class Trimmed(val audio: FloatArray, val speechSeconds: Double)

    private class Reference(
        val words: List<String>,
        val spellings: Map<Accent, List<List<String>?>>,
        val displaySpans: List<IntRange>,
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
        fetchFailure: String?,
    ): AccentResult {
        val built = SentenceReferenceBuilder.build(
            reference.words,
            reference.spellings.getValue(accent),
            reference.displaySpans,
        ) ?: return AccentResult.Invalid(fetchFailure ?: REASON_G2P_FAILED)
        val aligned = try {
            aligner.align(logPost, built.phones)
        } catch (e: Exception) {
            return AccentResult.Invalid(reasonOf(e))
        }
        val scored = try {
            scorePhones(logPost, built.phones, aligned)
        } catch (e: Exception) {
            return AccentResult.Invalid(reasonOf(e))
        }
        val words = built.wordSpans.indices.map { i ->
            val span = built.wordSpans[i]
            val wordPhones = scored.scores.subList(span.first, span.last + 1)
            val first = wordPhones.first().frames
            val last = wordPhones.last().frames
            val frames = if (first.isNotEmpty() && last.isNotEmpty()) {
                listOf(first.first(), last.last())
            } else {
                emptyList()
            }
            val wordGops = scored.rawGops.copyOfRange(span.first, span.last + 1)
            val displaySpan = built.displaySpans.getOrNull(i) ?: IntRange(-1, -1)
            val spanStart = displaySpan.first
            val spanEnd = if (spanStart < 0) -1 else displaySpan.last + 1
            WordScore(
                word = built.words[i],
                score = HalfEven.roundInt(PhoneScorer.to100(wordGops.average())),
                frames = frames,
                phones = wordPhones,
                spanStart = spanStart,
                spanEnd = spanEnd,
            )
        }
        return AccentResult.ValidSentence(
            speechSeconds = speechSeconds,
            words = words,
            sentenceScore = HalfEven.roundInt(PhoneScorer.to100(scored.rawGops.average())),
            alignScore = aligned.score,
            skippedWords = built.skippedWords,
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
        REASON_TOO_SHORT + "(" + String.format(java.util.Locale.US, "%.2f", speechSeconds) + "s)"

    /** 异常→可展示的失败原因；与 [SentenceNormalizer.reasonOf] 的标记一一对应。 */
    private fun reasonOf(e: Throwable): String = when (e) {
        is MissingPhonemeException -> REASON_G2P_FAILED
        is AlignmentException -> REASON_ALIGN_FAILED
        is IllegalStateException -> REASON_G2P_FAILED
        else -> REASON_UNKNOWN
    }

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
        val reasons = listOf(enGb, enUs)
            .filterIsInstance<AccentResult.Invalid>()
            .map { it.reason }
        return reasons.firstOrNull { it != REASON_UNKNOWN }
            ?: reasons.firstOrNull()
            ?: DEFAULT_FAILURE_REASON
    }

    companion object {
        private val WHITESPACE = Regex("\\s+")

        /** 启动自检语料：普通词、年份、邮箱各一。 */
        private val SELF_CHECK_SAMPLES = listOf("hello", "2024", "you@example.com")

        /** 失败原因标记：`SentenceNormalizer` 按这些子串映射 [InvalidReason]。 */
        const val REASON_TOO_SHORT = "有效语音过短"
        const val REASON_UNSUPPORTED_TEXT = "文本不支持评分"
        const val REASON_G2P_FAILED = "无法生成参考音素"
        const val REASON_ALIGN_FAILED = "音素对齐失败"
        const val REASON_UNKNOWN = "评测失败: 未知原因"
        const val DEFAULT_FAILURE_REASON = "评测失败: 有效语音过短"
    }
}
