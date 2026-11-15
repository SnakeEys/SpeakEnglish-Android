package com.english.app.ui.practice

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.english.app.data.lesson.AssetLessonRepository
import com.english.app.data.lesson.LessonCatalogResult
import com.english.app.data.player.AudioPlayer
import com.english.app.data.player.AudioPlayerProvider
import com.english.app.data.player.PlaybackState
import com.english.app.data.player.PlaybackStatus
import com.english.app.data.progress.SharedPreferencesProgressRepository
import com.english.app.domain.model.Lesson
import com.english.app.domain.model.LessonProgress
import com.english.app.domain.model.SingleChoiceQuestion
import com.english.app.domain.practice.AnswerOutcome
import com.english.app.domain.practice.PracticeAnswer
import com.english.app.domain.practice.PracticeSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface PracticeUiState {
    data object Loading : PracticeUiState
    data object Error : PracticeUiState
    data object Completed : PracticeUiState

    data class Question(
        val lessonTitle: String,
        val index: Int,
        val total: Int,
        val prompt: String,
        val isSingleChoice: Boolean,
        val options: List<String>,
        val selectedIndex: Int?,
        val textAnswer: String,
        val submitted: Boolean,
        val correct: Boolean,
        val correctAnswerText: String,
        val canGoPrevious: Boolean,
        val canGoNext: Boolean,
        val allAnswered: Boolean,
        val explanation: String?,
    ) : PracticeUiState
}

sealed interface PracticeEvent {
    data class OpenResult(
        val lessonId: String,
        val scorePercent: Int,
        val correctCount: Int,
        val total: Int,
        val wrongPrompts: List<String>,
        val wrongAnswers: List<String>,
    ) : PracticeEvent
}

class PracticeViewModel(
    application: Application,
    private val lessonId: String,
) : AndroidViewModel(application) {

    private val mutableState = MutableStateFlow<PracticeUiState>(PracticeUiState.Loading)
    val state: StateFlow<PracticeUiState> = mutableState.asStateFlow()

    private val eventChannel = Channel<PracticeEvent>(Channel.BUFFERED)
    val events: Flow<PracticeEvent> = eventChannel.receiveAsFlow()

    private val lessonRepository = AssetLessonRepository(application.assets)
    private val progressRepository = SharedPreferencesProgressRepository.create(application)
    private val player: AudioPlayer = AudioPlayerProvider.get(application)
    val playbackState: StateFlow<PlaybackState> = player.state

    private var lesson: Lesson? = null
    private var session: PracticeSession? = null
    private var loadJob: Job? = null

    /** 未提交的选择/输入，按题目 id 保存，切题后仍保留。 */
    private val draftAnswers = mutableMapOf<String, PracticeAnswer>()

    init {
        load()
    }

    fun retry() {
        load()
    }

    private fun load() {
        loadJob?.cancel()
        mutableState.value = PracticeUiState.Loading
        loadJob = viewModelScope.launch {
            when (val result = lessonRepository.loadLessons()) {
                is LessonCatalogResult.Failure -> mutableState.value = PracticeUiState.Error
                is LessonCatalogResult.Success -> {
                    val loaded = result.lessons.firstOrNull { it.id == lessonId }
                    if (loaded == null) {
                        mutableState.value = PracticeUiState.Error
                        return@launch
                    }
                    lesson = loaded
                    session = PracticeSession(loaded)
                    draftAnswers.clear()
                    showQuestion(0)
                }
            }
        }
    }

    fun selectOption(index: Int) {
        val current = mutableState.value as? PracticeUiState.Question ?: return
        if (current.submitted || !current.isSingleChoice) return
        if (index !in current.options.indices) return
        val currentSession = session ?: return
        draftAnswers[currentSession.currentQuestion().id] = PracticeAnswer.Choice(index)
        mutableState.value = current.copy(selectedIndex = index)
    }

    fun updateTextAnswer(text: String) {
        val current = mutableState.value as? PracticeUiState.Question ?: return
        if (current.submitted || current.isSingleChoice) return
        val currentSession = session ?: return
        val questionId = currentSession.currentQuestion().id
        if (text.isBlank()) {
            draftAnswers.remove(questionId)
        } else {
            draftAnswers[questionId] = PracticeAnswer.Text(text)
        }
        mutableState.value = current.copy(textAnswer = text)
    }

    fun submitAnswer() {
        val current = mutableState.value as? PracticeUiState.Question ?: return
        if (current.submitted) return
        val currentSession = session ?: return

        val answer = if (current.isSingleChoice) {
            val index = current.selectedIndex ?: return
            PracticeAnswer.Choice(index)
        } else {
            if (current.textAnswer.isBlank()) return
            PracticeAnswer.Text(current.textAnswer)
        }

        val outcome: AnswerOutcome = currentSession.submit(answer)
        val question = currentSession.currentQuestion()
        draftAnswers.remove(question.id)
        mutableState.value = current.copy(
            submitted = true,
            correct = outcome.correct,
            correctAnswerText = outcome.correctAnswerText,
            allAnswered = currentSession.allAnswered,
            explanation = question.explanation,
        )
    }

    fun goToPrevious() {
        val current = mutableState.value as? PracticeUiState.Question ?: return
        if (!current.canGoPrevious) return
        showQuestion(current.index - 1)
    }

    fun goToNext() {
        val current = mutableState.value as? PracticeUiState.Question ?: return
        if (!current.canGoNext) return
        showQuestion(current.index + 1)
    }

    fun goToNextUnanswered() {
        if (mutableState.value !is PracticeUiState.Question) return
        val currentSession = session ?: return
        if (currentSession.goToNextUnanswered()) {
            showQuestion(currentSession.currentIndex)
        }
    }

    fun showResult() {
        val currentSession = session ?: return
        if (!currentSession.allAnswered) return

        val scorePercent = currentSession.scorePercent()
        progressRepository.save(
            LessonProgress(
                lessonId = lessonId,
                lastScorePercent = scorePercent,
                completedAtMillis = System.currentTimeMillis(),
            ),
        )
        mutableState.value = PracticeUiState.Completed
        eventChannel.trySend(
            PracticeEvent.OpenResult(
                lessonId = lessonId,
                scorePercent = scorePercent,
                correctCount = currentSession.correctCount,
                total = currentSession.total,
                wrongPrompts = currentSession.wrongPrompts,
                wrongAnswers = currentSession.wrongAnswers,
            ),
        )
    }

    fun onPlayPause() {
        if (playbackState.value.status == PlaybackStatus.PLAYING) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun onReplay() {
        player.seekTo(0L)
        player.play()
    }

    fun onScreenStopped() {
        player.pause()
    }

    override fun onCleared() {
        AudioPlayerProvider.release()
        super.onCleared()
    }

    private fun showQuestion(index: Int) {
        val currentSession = session ?: return
        currentSession.goTo(index)
        val question = currentSession.currentQuestion()
        player.prepare(question.audio)
        val record = currentSession.currentRecord()
        val draft = draftAnswers[question.id]
        mutableState.value = PracticeUiState.Question(
            lessonTitle = lesson?.title.orEmpty(),
            index = index,
            total = currentSession.total,
            prompt = question.prompt,
            isSingleChoice = question is SingleChoiceQuestion,
            options = (question as? SingleChoiceQuestion)?.options.orEmpty(),
            selectedIndex = when {
                record?.answer is PracticeAnswer.Choice -> (record.answer as PracticeAnswer.Choice).index
                draft is PracticeAnswer.Choice -> draft.index
                else -> null
            },
            textAnswer = when {
                record?.answer is PracticeAnswer.Text -> (record.answer as PracticeAnswer.Text).value
                draft is PracticeAnswer.Text -> draft.value
                else -> ""
            },
            submitted = record != null,
            correct = record?.outcome?.correct ?: false,
            correctAnswerText = record?.outcome?.correctAnswerText.orEmpty(),
            canGoPrevious = index > 0,
            canGoNext = index < currentSession.total - 1,
            allAnswered = currentSession.allAnswered,
            explanation = if (record != null) question.explanation else null,
        )
    }

    class Factory(
        private val application: Application,
        private val lessonId: String,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PracticeViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return PracticeViewModel(application, lessonId) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
