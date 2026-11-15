package com.english.app.ui.result

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import com.english.app.R
import com.english.app.ui.common.UpNavigableActivity
import com.english.app.ui.practice.PracticeActivity

class ResultActivity : UpNavigableActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result)

        val lessonId = intent.getStringExtra(EXTRA_LESSON_ID).orEmpty()
        val scorePercent = intent.getIntExtra(EXTRA_SCORE_PERCENT, 0)
        val correctCount = intent.getIntExtra(EXTRA_CORRECT_COUNT, 0)
        val total = intent.getIntExtra(EXTRA_TOTAL, 0)
        val wrongPrompts = intent.getStringArrayListExtra(EXTRA_WRONG_PROMPTS).orEmpty()
        val wrongAnswers = intent.getStringArrayListExtra(EXTRA_WRONG_ANSWERS).orEmpty()

        findViewById<TextView>(R.id.scoreText).text =
            getString(R.string.result_score_format, scorePercent)
        findViewById<TextView>(R.id.summaryText).text =
            getString(R.string.result_summary_format, correctCount, total)

        val wrongList = findViewById<TextView>(R.id.wrongList)
        wrongList.text = if (wrongPrompts.isEmpty()) {
            getString(R.string.result_no_wrong)
        } else {
            wrongPrompts.mapIndexed { index, prompt ->
                getString(
                    R.string.result_wrong_item_format,
                    prompt,
                    wrongAnswers.getOrElse(index) { "" },
                )
            }.joinToString("\n\n")
        }

        findViewById<Button>(R.id.retryButton).setOnClickListener {
            startActivity(PracticeActivity.newIntent(this, lessonId))
            finish()
        }
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
    }

    companion object {
        private const val EXTRA_LESSON_ID = "extra_lesson_id"
        private const val EXTRA_SCORE_PERCENT = "extra_score_percent"
        private const val EXTRA_CORRECT_COUNT = "extra_correct_count"
        private const val EXTRA_TOTAL = "extra_total"
        private const val EXTRA_WRONG_PROMPTS = "extra_wrong_prompts"
        private const val EXTRA_WRONG_ANSWERS = "extra_wrong_answers"

        fun newIntent(
            context: Context,
            lessonId: String,
            scorePercent: Int,
            correctCount: Int,
            total: Int,
            wrongPrompts: ArrayList<String>,
            wrongAnswers: ArrayList<String>,
        ): Intent {
            return Intent(context, ResultActivity::class.java)
                .putExtra(EXTRA_LESSON_ID, lessonId)
                .putExtra(EXTRA_SCORE_PERCENT, scorePercent)
                .putExtra(EXTRA_CORRECT_COUNT, correctCount)
                .putExtra(EXTRA_TOTAL, total)
                .putExtra(EXTRA_WRONG_PROMPTS, wrongPrompts)
                .putExtra(EXTRA_WRONG_ANSWERS, wrongAnswers)
        }
    }
}
