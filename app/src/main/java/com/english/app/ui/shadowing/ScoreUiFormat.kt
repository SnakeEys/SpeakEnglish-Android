package com.english.app.ui.shadowing

import android.content.Context
import com.english.app.R
import com.english.app.domain.pronunciation.Accent
import com.english.app.domain.pronunciation.PhoneScoreView
import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView
import androidx.annotation.ColorRes
import androidx.annotation.StringRes

/**
 * 评分口径的文案与颜色映射：Activity 与底部弹窗共用，避免两处各写一份。
 */
internal object ScoreUiFormat {

    @StringRes
    fun bandLabelRes(band: ScoreBand): Int = when (band) {
        ScoreBand.EXCELLENT -> R.string.pron_band_excellent
        ScoreBand.GOOD -> R.string.pron_band_good
        ScoreBand.FAIR -> R.string.pron_band_fair
        ScoreBand.WEAK -> R.string.pron_band_weak
        ScoreBand.POOR -> R.string.pron_band_poor
    }

    @ColorRes
    fun bandColorRes(band: ScoreBand): Int = when (band) {
        ScoreBand.EXCELLENT -> R.color.pron_band_excellent
        ScoreBand.GOOD -> R.color.pron_band_good
        ScoreBand.FAIR -> R.color.pron_band_fair
        ScoreBand.WEAK -> R.color.pron_band_weak
        ScoreBand.POOR -> R.color.pron_band_poor
    }

    @StringRes
    fun accentLabelRes(accent: Accent): Int = when (accent) {
        Accent.EnGb -> R.string.pron_accent_en_gb
        Accent.EnUs -> R.string.pron_accent_en_us
    }

    /** 音素档位文案：与 `PhoneScorer.label` 的三档一一对应。 */
    @StringRes
    fun phoneLabelRes(label: String): Int = when (label) {
        "correct" -> R.string.pron_phone_correct
        "ok-ish" -> R.string.pron_phone_okish
        else -> R.string.pron_phone_wrong
    }

    /** 音素档位颜色：复用词级档位色系（好/一般/差）。 */
    @ColorRes
    fun phoneColorRes(label: String): Int = when (label) {
        "correct" -> R.color.pron_band_good
        "ok-ish" -> R.color.pron_band_weak
        else -> R.color.pron_band_poor
    }

    fun phoneText(context: Context, phones: List<PhoneScoreView>): CharSequence {
        if (phones.isEmpty()) return context.getString(R.string.pron_phone_empty)
        val builder = android.text.SpannableStringBuilder()
        phones.forEachIndexed { index, phone ->
            if (index > 0) builder.append(" · ")
            val start = builder.length
            builder.append(phone.phone)
            builder.append(' ')
            builder.append(phone.score.toString())
            builder.setSpan(
                android.text.style.ForegroundColorSpan(
                    androidx.core.content.ContextCompat.getColor(
                        context,
                        phoneColorRes(phone.label),
                    ),
                ),
                start,
                builder.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        return builder
    }

    fun scoreText(context: Context, word: WordScoreView): String =
        context.getString(
            R.string.word_sheet_score_format,
            word.score,
            context.getString(bandLabelRes(word.band)),
        )
}