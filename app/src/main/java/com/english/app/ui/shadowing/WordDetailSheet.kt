package com.english.app.ui.shadowing

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import com.english.app.R
import com.english.app.domain.pronunciation.Accent
import com.english.app.domain.pronunciation.WordScoreView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

/**
 * 单词详情弹窗：单词、音标（英/美）、发音按钮、收藏与释义区；
 * 有本次评分时追加词分与逐音素三档。弹窗只持有打开时的快照，评分变化时由 Activity 关闭。
 */
object WordDetailSheet {

    data class Content(
        val word: String,
        val score: WordScoreView?,
        val ipaGb: String,
        val ipaUs: String,
        val ipaWeak: String? = null,
        val meaning: String,
        val saved: Boolean,
        val adoptedAccent: Accent,
        val speakEnabledGb: Boolean,
        val speakEnabledUs: Boolean,
        val meaningActionLabel: String? = null,
        val meaningActionEnabled: Boolean = true,
    )

    fun show(
        context: Context,
        content: Content,
        onSpeak: (Accent) -> Unit,
        onToggleFavorite: () -> Boolean,
        onMeaningAction: () -> Unit = {},
    ): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        val view = LayoutInflater.from(context).inflate(R.layout.view_word_score_sheet, null)
        view.findViewById<TextView>(R.id.wordSheetWord).text = content.word

        val scoreSection = view.findViewById<View>(R.id.wordSheetScoreSection)
        val score = content.score
        if (score == null) {
            scoreSection.visibility = View.GONE
        } else {
            scoreSection.visibility = View.VISIBLE
            view.findViewById<TextView>(R.id.wordSheetScore).text =
                ScoreUiFormat.scoreText(context, score)
            view.findViewById<TextView>(R.id.wordSheetPhones).text =
                ScoreUiFormat.phoneText(context, score.phones)
            view.findViewById<TextView>(R.id.wordSheetLegend).text = context.getString(
                R.string.word_sheet_legend_format,
                context.getString(ScoreUiFormat.accentLabelRes(content.adoptedAccent)),
            )
        }

        view.findViewById<TextView>(R.id.wordSheetIpaGb).text = context.getString(
            R.string.word_sheet_ipa_format,
            context.getString(R.string.pron_accent_en_gb),
            content.ipaGb.ifBlank { context.getString(R.string.word_sheet_ipa_unavailable) },
        )
        view.findViewById<TextView>(R.id.wordSheetIpaUs).text = context.getString(
            R.string.word_sheet_ipa_format,
            context.getString(R.string.pron_accent_en_us),
            content.ipaUs.ifBlank { context.getString(R.string.word_sheet_ipa_unavailable) },
        )
        val weakView = view.findViewById<TextView>(R.id.wordSheetIpaWeak)
        if (content.ipaWeak == null) {
            weakView.visibility = View.GONE
        } else {
            weakView.visibility = View.VISIBLE
            weakView.text = context.getString(R.string.word_sheet_ipa_weak_format, content.ipaWeak)
        }
        view.findViewById<TextView>(R.id.wordSheetMeaning).text =
            content.meaning.ifBlank { context.getString(R.string.wordbook_meaning_unavailable) }

        val meaningAction = view.findViewById<MaterialButton>(R.id.wordSheetMeaningAction)
        if (content.meaningActionLabel == null) {
            meaningAction.visibility = View.GONE
        } else {
            meaningAction.visibility = View.VISIBLE
            meaningAction.text = content.meaningActionLabel
            meaningAction.isEnabled = content.meaningActionEnabled
            meaningAction.setOnClickListener { onMeaningAction() }
        }

        val speakGb = view.findViewById<MaterialButton>(R.id.wordSheetSpeakGb)
        val speakUs = view.findViewById<MaterialButton>(R.id.wordSheetSpeakUs)
        speakGb.isEnabled = content.speakEnabledGb
        speakUs.isEnabled = content.speakEnabledUs
        speakGb.setOnClickListener { onSpeak(Accent.EnGb) }
        speakUs.setOnClickListener { onSpeak(Accent.EnUs) }

        val favorite = view.findViewById<MaterialButton>(R.id.wordSheetFavorite)
        favorite.setText(
            if (content.saved) R.string.word_sheet_favorite_remove else R.string.word_sheet_favorite_add,
        )
        favorite.setOnClickListener {
            val nowSaved = onToggleFavorite()
            favorite.setText(
                if (nowSaved) {
                    R.string.word_sheet_favorite_remove
                } else {
                    R.string.word_sheet_favorite_add
                },
            )
        }

        dialog.setContentView(view)
        dialog.show()
        return dialog
    }
}