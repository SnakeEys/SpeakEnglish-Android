package com.english.app.ui.shadowing

import android.content.Context
import android.view.LayoutInflater
import android.widget.TextView
import com.english.app.R
import com.english.app.domain.pronunciation.Accent
import com.english.app.domain.pronunciation.WordScoreView
import com.google.android.material.bottomsheet.BottomSheetDialog

/**
 * 词级评分明细弹窗：单词、词分、采用口音音标、逐音素三档。
 *
 * 弹窗只持有打开时的不可变快照；评分状态变化时由 Activity 关闭，避免显示旧数据。
 */
object WordScoreSheet {

    fun show(context: Context, word: WordScoreView, accent: Accent): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        val view = LayoutInflater.from(context).inflate(R.layout.view_word_score_sheet, null)
        view.findViewById<TextView>(R.id.wordSheetWord).text = word.word
        view.findViewById<TextView>(R.id.wordSheetScore).text =
            ScoreUiFormat.scoreText(context, word)
        val ipa = word.phones.joinToString("") { it.phone }
        view.findViewById<TextView>(R.id.wordSheetIpa).text = if (ipa.isBlank()) {
            context.getString(R.string.word_sheet_ipa_unavailable)
        } else {
            "/$ipa/"
        }
        view.findViewById<TextView>(R.id.wordSheetPhones).text =
            ScoreUiFormat.phoneText(context, word.phones)
        view.findViewById<TextView>(R.id.wordSheetLegend).text = context.getString(
            R.string.word_sheet_legend_format,
            context.getString(ScoreUiFormat.accentLabelRes(accent)),
        )
        dialog.setContentView(view)
        dialog.show()
        return dialog
    }
}