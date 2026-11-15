package com.english.app.ui.practice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.data.player.PlaybackState
import com.english.app.data.player.PlaybackStatus
import com.english.app.ui.common.StateView
import com.english.app.ui.common.messageRes
import com.english.app.ui.result.ResultActivity
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class PracticeActivity : AppCompatActivity() {

    private val viewModel: PracticeViewModel by lazy {
        ViewModelProvider(
            this,
            PracticeViewModel.Factory(application, intent.getStringExtra(EXTRA_LESSON_ID).orEmpty()),
        )[PracticeViewModel::class.java]
    }

    private lateinit var progressText: TextView
    private lateinit var contentColumn: View
    private lateinit var stateView: StateView
    private lateinit var questionScroll: View
    private lateinit var questionPrompt: TextView
    private lateinit var playButton: Button
    private lateinit var answerGroup: RadioGroup
    private lateinit var answerInputLayout: TextInputLayout
    private lateinit var answerInput: TextInputEditText
    private lateinit var feedbackText: TextView
    private lateinit var playbackErrorText: TextView
    private lateinit var submitButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lessonId = intent.getStringExtra(EXTRA_LESSON_ID)
        if (lessonId.isNullOrBlank()) {
            finish()
            return
        }
        setContentView(R.layout.activity_practice)

        progressText = findViewById(R.id.progressText)
        contentColumn = findViewById(R.id.contentColumn)
        stateView = findViewById(R.id.stateView)
        questionScroll = findViewById(R.id.questionScroll)
        questionPrompt = findViewById(R.id.questionPrompt)
        playButton = findViewById(R.id.playButton)
        answerGroup = findViewById(R.id.answerGroup)
        answerInputLayout = findViewById(R.id.answerInputLayout)
        answerInput = findViewById(R.id.answerInput)
        feedbackText = findViewById(R.id.feedbackText)
        playbackErrorText = findViewById(R.id.playbackErrorText)
        submitButton = findViewById(R.id.submitButton)

        playButton.setOnClickListener { viewModel.onPlayPause() }
        findViewById<Button>(R.id.replayButton).setOnClickListener { viewModel.onReplay() }
        submitButton.setOnClickListener {
            val current = viewModel.state.value
            if (current is PracticeUiState.Question && current.submitted) {
                viewModel.nextQuestion()
            } else {
                viewModel.submitAnswer()
            }
        }
        answerInput.doAfterTextChanged { editable ->
            viewModel.updateTextAnswer(editable?.toString().orEmpty())
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch { viewModel.playbackState.collect(::renderPlayback) }
                launch { viewModel.events.collect(::handleEvent) }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onScreenStopped()
    }

    private fun render(state: PracticeUiState) {
        when (state) {
            PracticeUiState.Loading -> {
                contentColumn.isVisible = false
                stateView.showLoading()
            }
            PracticeUiState.Error -> {
                contentColumn.isVisible = false
                stateView.showError(getString(R.string.practice_load_error)) {
                    viewModel.retry()
                }
            }
            PracticeUiState.Completed -> {
                contentColumn.isVisible = false
                stateView.hide()
            }
            is PracticeUiState.Question -> {
                stateView.hide()
                contentColumn.isVisible = true
                renderQuestion(state)
            }
        }
    }

    private fun renderQuestion(state: PracticeUiState.Question) {
        questionScroll.visibility = View.VISIBLE
        submitButton.visibility = View.VISIBLE
        progressText.text = getString(
            R.string.practice_progress_format,
            state.index + 1,
            state.total,
        )
        questionPrompt.text = state.prompt

        answerGroup.visibility = if (state.isSingleChoice) View.VISIBLE else View.GONE
        answerInputLayout.visibility = if (state.isSingleChoice) View.GONE else View.VISIBLE
        answerInput.isEnabled = !state.submitted

        if (state.isSingleChoice) {
            if (answerGroup.childCount != state.options.size) {
                answerGroup.removeAllViews()
                state.options.forEachIndexed { index, option ->
                    val radioButton = MaterialRadioButton(this).apply {
                        id = View.generateViewId()
                        text = option
                        isEnabled = !state.submitted
                        layoutParams = RadioGroup.LayoutParams(
                            RadioGroup.LayoutParams.MATCH_PARENT,
                            RadioGroup.LayoutParams.WRAP_CONTENT,
                        )
                        setOnClickListener { viewModel.selectOption(index) }
                    }
                    answerGroup.addView(radioButton)
                }
            }
            for (index in 0 until answerGroup.childCount) {
                val radioButton = answerGroup.getChildAt(index) as MaterialRadioButton
                radioButton.isChecked = index == state.selectedIndex
                radioButton.isEnabled = !state.submitted
            }
        }

        val text = state.textAnswer
        if (answerInput.text?.toString() != text) {
            answerInput.setText(text)
            answerInput.setSelection(text.length)
        }

        if (state.submitted) {
            feedbackText.visibility = View.VISIBLE
            feedbackText.text = if (state.correct) {
                getString(R.string.practice_feedback_correct)
            } else {
                getString(R.string.practice_feedback_wrong, state.correctAnswerText)
            }
            feedbackText.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (state.correct) R.color.answer_correct else R.color.answer_wrong,
                ),
            )
        } else {
            feedbackText.visibility = View.GONE
        }

        submitButton.text = when {
            state.submitted && state.index == state.total - 1 -> getString(R.string.practice_see_result)
            state.submitted -> getString(R.string.practice_next)
            else -> getString(R.string.practice_submit)
        }
        submitButton.isEnabled = state.submitted ||
            if (state.isSingleChoice) {
                state.selectedIndex != null
            } else {
                state.textAnswer.isNotBlank()
            }
    }

    private fun renderPlayback(state: PlaybackState) {
        playButton.text = getString(
            if (state.status == PlaybackStatus.PLAYING) R.string.practice_pause
            else R.string.practice_play,
        )
        val error = state.error
        playbackErrorText.isVisible = error != null
        playbackErrorText.text = error?.let { getString(it.messageRes()) }.orEmpty()
    }

    private fun handleEvent(event: PracticeEvent) {
        when (event) {
            is PracticeEvent.OpenResult -> {
                startActivity(
                    ResultActivity.newIntent(
                        context = this,
                        lessonId = event.lessonId,
                        scorePercent = event.scorePercent,
                        correctCount = event.correctCount,
                        total = event.total,
                        wrongPrompts = ArrayList(event.wrongPrompts),
                        wrongAnswers = ArrayList(event.wrongAnswers),
                    ),
                )
                finish()
            }
        }
    }

    companion object {
        private const val EXTRA_LESSON_ID = "extra_lesson_id"

        fun newIntent(context: Context, lessonId: String): Intent {
            return Intent(context, PracticeActivity::class.java)
                .putExtra(EXTRA_LESSON_ID, lessonId)
        }
    }
}
