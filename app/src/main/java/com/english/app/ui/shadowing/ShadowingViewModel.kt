package com.english.app.ui.shadowing

import android.app.ActivityManager
import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.english.app.R
import com.english.app.data.lesson.AssetLessonRepository
import com.english.app.data.lesson.LessonCatalogResult
import com.english.app.data.library.RemoteLibraryRepository
import com.english.app.data.library.ArticleRepository
import com.english.app.data.net.NetworkStatus
import com.english.app.data.player.AudioPlayer
import com.english.app.data.player.AudioPlayerProvider
import com.english.app.data.player.PlaybackStatus
import com.english.app.data.progress.SegmentScoreRepository
import com.english.app.data.progress.articleProgressRepository
import com.english.app.data.progress.segmentScoreRepository
import com.english.app.data.pronunciation.DownloadResult
import com.english.app.data.pronunciation.ModelState
import com.english.app.data.pronunciation.PronunciationProvider
import com.english.app.data.recorder.AudioRecordVoiceRecorder
import com.english.app.data.recorder.RecordingResult
import com.english.app.data.recorder.VoiceRecorder
import com.english.app.data.settings.PronSettings
import com.english.app.data.shadowing.ShadowingLoadError
import com.english.app.data.shadowing.ShadowingLoadResult
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.SegmentScore
import com.english.app.domain.model.ShadowingSegment
import com.english.app.domain.model.ShadowingSource
import com.english.app.domain.progress.ShadowingNavigation
import com.english.app.domain.progress.ShadowingProgressRules
import com.english.app.domain.progress.ShadowingResume
import com.english.app.domain.pronunciation.AdvicePicker
import com.english.app.domain.pronunciation.InvalidReason
import com.english.app.domain.pronunciation.NormalizedOutcome
import com.english.app.domain.pronunciation.NormalizedSentence
import com.english.app.domain.pronunciation.SentenceNormalizer
import com.english.app.domain.pronunciation.WavDecoder
import com.english.app.ui.common.messageRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.random.Random

sealed interface ShadowingUiState {
    data object Loading : ShadowingUiState
    data class LoadError(val messageRes: Int) : ShadowingUiState
    data object Empty : ShadowingUiState
    data object OfflineNoCache : ShadowingUiState

    data class Segment(
        val index: Int,
        val total: Int,
        val text: String,
        val stage: ShadowingStage,
        val errorTextRes: Int?,
        val permissionDenied: Boolean,
        val retryable: Boolean = true,
        val scoring: ScoringUi = ScoringUi.Idle,
    ) : ShadowingUiState
}

enum class ShadowingStage { DEMO_PLAYING, AWAITING, RECORDING, RECORDED, REPLAYING, ALL_DONE }

/** 当前句的评分展示状态；[ScoringUi.Scored] 只带归一化结果，不带原始 JSON。 */
sealed interface ScoringUi {
    data object Idle : ScoringUi
    data object Scoring : ScoringUi
    data class Scored(val value: NormalizedSentence, val adviceVariant: Int) : ScoringUi
    data class Invalid(val reason: InvalidReason) : ScoringUi
    data object Unavailable : ScoringUi

    /** 内存不足的设备：明确告知不支持评分，而不是等到 OOM。 */
    data object Unsupported : ScoringUi
}

/** 跟读页需要主动问用户的问题：是否启用评分、缺少模型时是否去下载。 */
sealed interface ScoringPrompt {
    data object AskEnable : ScoringPrompt
    data object AskDownload : ScoringPrompt
}

private sealed interface LoadOutcome {
    data class Content(val segments: List<ShadowingSegment>) : LoadOutcome
    data object Empty : LoadOutcome
    data object OfflineNoCache : LoadOutcome
    data class Error(val messageRes: Int) : LoadOutcome
}

private fun ShadowingLoadError.shadowingMessageRes(): Int = when (this) {
    ShadowingLoadError.LRC_MISSING -> R.string.shadowing_error_lrc_missing
    ShadowingLoadError.LRC_UNAVAILABLE -> R.string.shadowing_error_lrc_unavailable
    ShadowingLoadError.ITEM_UNAVAILABLE -> R.string.shadowing_error_item_unavailable
    ShadowingLoadError.NO_SEGMENTS -> R.string.shadowing_lesson_list_empty
    ShadowingLoadError.OFFLINE_NO_CACHE -> R.string.shadowing_error_offline_no_cache
}

class ShadowingViewModel(
    application: Application,
    private val source: ShadowingSource,
) : AndroidViewModel(application) {

    private val mutableState = MutableStateFlow<ShadowingUiState>(ShadowingUiState.Loading)
    val state: StateFlow<ShadowingUiState> = mutableState.asStateFlow()

    private val lessonRepository = AssetLessonRepository(application.assets)
    private val remoteRepository = RemoteLibraryRepository(application.filesDir)
    private val articleRepository = ArticleRepository(application.filesDir)
    private val networkStatus = NetworkStatus(application)
    private val progressRepository = articleProgressRepository(application)
    private val remoteItemId = (source as? ShadowingSource.RemoteItem)?.itemId
    private val player: AudioPlayer = AudioPlayerProvider.get(application)
    private val recorder: VoiceRecorder = AudioRecordVoiceRecorder()

    private var segments: List<ShadowingSegment> = emptyList()
    private var currentIndex = 0
    private var pendingResumeMs: Long? = null
    private var currentRecording: RecordingResult? = null
    private var segmentJob: Job? = null
    private var replayJob: Job? = null
    private var recordTimeoutJob: Job? = null

    private val models = PronunciationProvider.models(application)
    private val settings = PronSettings.create(application)
    private val segmentScores: SegmentScoreRepository = segmentScoreRepository(application)
    val modelState: StateFlow<ModelState> = models.state
    private val mutablePrompt = MutableStateFlow<ScoringPrompt?>(null)
    val prompt: StateFlow<ScoringPrompt?> = mutablePrompt.asStateFlow()
    private val mutableDownloadOutcome = MutableStateFlow<DownloadResult?>(null)
    val downloadOutcome: StateFlow<DownloadResult?> = mutableDownloadOutcome.asStateFlow()
    private val mutableCompletion = MutableStateFlow(false)
    val completionEvent: StateFlow<Boolean> = mutableCompletion.asStateFlow()
    private var completionJob: Job? = null
    private var promptSeen = false
    private var scoringJob: Job? = null

    /** 低内存设备（<4 GB 的 low-RAM 标记）不加载模型，直接给出「本机不支持评分」。 */
    private val lowRam = application.getSystemService(ActivityManager::class.java).isLowRamDevice

    init {
        load()
        if (!lowRam) {
            viewModelScope.launch(Dispatchers.IO) { models.prepare() }
        }
        viewModelScope.launch {
            models.state.collect { if (it is ModelState.Ready) maybeScore() }
        }
    }

    fun reload() {
        load()
    }

    fun onRecordStart() {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.stage != ShadowingStage.AWAITING && current.stage != ShadowingStage.RECORDED) {
            return
        }
        player.pause()
        segmentJob?.cancel()
        replayJob?.cancel()
        scoringJob?.cancel()
        scoringJob = null
        deleteRecording()

        val file = File(
            getApplication<Application>().cacheDir,
            "shadowing/attempt_${System.currentTimeMillis()}.wav",
        )
        if (recorder.start(file)) {
            updateSegment {
                it.copy(
                    stage = ShadowingStage.RECORDING,
                    errorTextRes = null,
                    permissionDenied = false,
                    scoring = ScoringUi.Idle,
                )
            }
            recordTimeoutJob?.cancel()
            recordTimeoutJob = viewModelScope.launch {
                delay(MAX_RECORDING_MS)
                if (currentStage() == ShadowingStage.RECORDING) {
                    onRecordStop()
                }
            }
        } else {
            file.delete()
            updateSegment {
                it.copy(
                    errorTextRes = R.string.shadowing_error_recorder,
                    retryable = true,
                )
            }
        }
    }

    fun onRecordStop() {
        if (currentStage() != ShadowingStage.RECORDING) return
        recordTimeoutJob?.cancel()
        recordTimeoutJob = null

        val result = recorder.stop()
        val tooShort = result != null && result.durationMs < MIN_RECORDING_MS
        if (result == null || tooShort) {
            result?.file?.delete()
            deleteRecording()
            updateSegment {
                it.copy(
                    stage = ShadowingStage.AWAITING,
                    errorTextRes = R.string.shadowing_error_too_short,
                    retryable = !tooShort,
                )
            }
            return
        }
        currentRecording = result
        updateSegment { it.copy(stage = ShadowingStage.RECORDED, errorTextRes = null) }
        maybeScore()
    }

    fun onPermissionDenied() {
        updateSegment {
            it.copy(
                errorTextRes = R.string.shadowing_error_permission,
                permissionDenied = true,
                retryable = true,
            )
        }
    }

    fun onReplayRecording() {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        when (current.stage) {
            ShadowingStage.RECORDING -> Unit
            ShadowingStage.REPLAYING -> {
                replayJob?.cancel()
                player.pause()
                updateSegment { it.copy(stage = ShadowingStage.RECORDED) }
            }
            else -> {
                val recording = currentRecording ?: return
                replayJob?.cancel()
                replayJob = viewModelScope.launch {
                    val recordingSource = MediaSource.LocalFile(recording.file.path)
                    if (!prepareAndWait(recordingSource)) {
                        updateSegment {
                            it.copy(
                                errorTextRes = playbackErrorRes(recordingSource),
                                retryable = true,
                            )
                        }
                        return@launch
                    }
                    updateSegment { it.copy(stage = ShadowingStage.REPLAYING, errorTextRes = null) }
                    player.play()
                    awaitCompletion()
                    player.pause()
                    if (currentStage() == ShadowingStage.REPLAYING) {
                        updateSegment { it.copy(stage = ShadowingStage.RECORDED) }
                    }
                }
            }
        }
    }

    fun onReplayDemo() {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.stage == ShadowingStage.RECORDING ||
            current.stage == ShadowingStage.REPLAYING ||
            current.stage == ShadowingStage.DEMO_PLAYING
        ) {
            return
        }
        if (current.stage == ShadowingStage.ALL_DONE) return
        startSegment()
    }

    fun onPrevious() {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (!ShadowingNavigation.canGoPrevious(current.index)) return
        if (current.stage != ShadowingStage.AWAITING &&
            current.stage != ShadowingStage.RECORDED &&
            current.stage != ShadowingStage.RECORDING
        ) {
            return
        }
        cancelRecordingAndPlayback()
        currentIndex = ShadowingNavigation.previousIndex(currentIndex)
        persist(currentIndex, 0L, completed = false)
        startSegment()
    }

    fun onNext() {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.stage != ShadowingStage.RECORDED) return
        deleteRecording()
        if (!ShadowingNavigation.isLast(currentIndex, segments.size)) {
            currentIndex += 1
            persist(currentIndex, segments[currentIndex].startMs, completed = false)
            startSegment()
        } else {
            completeArticle()
        }
    }

    /** 一次性完成事件：Activity 播放动画前调用，防止重建重复播放。 */
    fun onCompletionHandled() {
        mutableCompletion.value = false
    }

    /** 先落库完成标记（不可取消），再发布完成事件；动画播放时数据已可查询。 */
    private fun completeArticle() {
        if (completionJob?.isActive == true) return
        cancelRecordingAndPlayback()
        updateSegment { it.copy(stage = ShadowingStage.ALL_DONE, errorTextRes = null) }
        val lastIndex = currentIndex
        completionJob = viewModelScope.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                saveProgress(lastIndex, 0L, completed = true)
            }
            mutableCompletion.value = true
        }
    }

    private fun cancelRecordingAndPlayback() {
        segmentJob?.cancel()
        segmentJob = null
        replayJob?.cancel()
        replayJob = null
        recordTimeoutJob?.cancel()
        recordTimeoutJob = null
        scoringJob?.cancel()
        scoringJob = null
        player.pause()
        recorder.cancel()
        deleteRecording()
    }

    fun onRetry() {
        updateSegment { it.copy(errorTextRes = null, permissionDenied = false) }
    }

    fun onScreenStopped() {
        val positionMs = player.currentPositionMs()
        cancelRecordingAndPlayback()
        if (currentStage() != ShadowingStage.ALL_DONE) {
            persist(currentIndex, positionMs, completed = false)
        }
        val stage = currentStage()
        if (stage == ShadowingStage.RECORDING ||
            stage == ShadowingStage.DEMO_PLAYING ||
            stage == ShadowingStage.REPLAYING ||
            stage == ShadowingStage.RECORDED
        ) {
            updateSegment { it.copy(stage = ShadowingStage.AWAITING, errorTextRes = null) }
        }
    }

    override fun onCleared() {
        segmentJob?.cancel()
        replayJob?.cancel()
        recordTimeoutJob?.cancel()
        scoringJob?.cancel()
        recorder.cancel()
        deleteRecording()
        super.onCleared()
    }

    private fun load() {
        mutableState.value = ShadowingUiState.Loading
        viewModelScope.launch {
            when (val outcome = loadSegments()) {
                LoadOutcome.Empty -> mutableState.value = ShadowingUiState.Empty
                LoadOutcome.OfflineNoCache ->
                    mutableState.value = ShadowingUiState.OfflineNoCache
                is LoadOutcome.Error -> {
                    mutableState.value = ShadowingUiState.LoadError(outcome.messageRes)
                }
                is LoadOutcome.Content -> {
                    segments = outcome.segments
                    val resume = withContext(Dispatchers.IO) { applyProgress(outcome.segments) }
                    currentIndex = resume.index
                    pendingResumeMs = resume.positionMs.takeIf { it > 0L }
                    mutableState.value = ShadowingUiState.Segment(
                        index = currentIndex,
                        total = segments.size,
                        text = segments[currentIndex].text,
                        stage = ShadowingStage.AWAITING,
                        errorTextRes = null,
                        permissionDenied = false,
                    )
                    startSegment()
                }
            }
        }
    }

    private suspend fun loadSegments(): LoadOutcome = when (source) {
        is ShadowingSource.AssetLesson -> loadAsset(source.lessonId)
        is ShadowingSource.RemoteItem -> loadRemote(source.itemId)
    }

    private suspend fun loadAsset(lessonId: String): LoadOutcome {
        val lessons = when (val catalog = lessonRepository.loadLessons()) {
            is LessonCatalogResult.Failure -> {
                return LoadOutcome.Error(R.string.shadowing_lesson_list_error)
            }
            is LessonCatalogResult.Success -> catalog.lessons
        }
        val lesson = lessons.firstOrNull { it.id == lessonId }
            ?: return LoadOutcome.Error(R.string.shadowing_error_item_unavailable)
        return when (val result = lessonRepository.loadShadowing(lesson)) {
            ShadowingLoadResult.Empty -> LoadOutcome.Empty
            is ShadowingLoadResult.Failure -> LoadOutcome.Error(result.error.shadowingMessageRes())
            is ShadowingLoadResult.Success -> LoadOutcome.Content(result.segments)
        }
    }

    private suspend fun loadRemote(itemId: String): LoadOutcome {
        val item = remoteRepository.findCachedItem(itemId)
        if (!networkStatus.isOnline() && (item == null || !articleRepository.isFullyCached(item))) {
            return LoadOutcome.OfflineNoCache
        }
        return when (val result = remoteRepository.loadShadowing(itemId)) {
            ShadowingLoadResult.Empty -> LoadOutcome.Empty
            is ShadowingLoadResult.Failure -> LoadOutcome.Error(result.error.shadowingMessageRes())
            is ShadowingLoadResult.Success -> LoadOutcome.Content(result.segments)
        }
    }

    /** 读取已存进度；已完成文章在此重置为未完成并从第 1 段开始。 */
    private fun applyProgress(loaded: List<ShadowingSegment>): ShadowingResume {
        val articleId = remoteItemId ?: return ShadowingResume(0, 0L, false)
        val resume = ShadowingProgressRules.resume(
            progress = progressRepository.get(articleId),
            lastSegmentIndex = loaded.lastIndex,
        )
        val now = System.currentTimeMillis()
        if (resume.reset) {
            progressRepository.reset(articleId, now)
        } else {
            progressRepository.save(
                ArticleProgress(
                    articleId = articleId,
                    lastSegmentIndex = resume.index,
                    lastPositionMs = resume.positionMs,
                    completed = false,
                    lastPracticedAtMs = now,
                    completedAtMs = null,
                ),
            )
        }
        return resume
    }

    private fun startSegment() {
        val segment = segments.getOrNull(currentIndex) ?: return
        val index = currentIndex
        segmentJob?.cancel()
        replayJob?.cancel()
        player.pause()
        updateSegment {
            it.copy(
                index = currentIndex,
                total = segments.size,
                text = segment.text,
                stage = ShadowingStage.DEMO_PLAYING,
                errorTextRes = null,
                retryable = true,
                scoring = ScoringUi.Idle,
            )
        }
        maybeAskEnable()
        segmentJob = viewModelScope.launch {
            if (!prepareAndWait(segment.audio)) {
                updateSegment {
                    it.copy(
                        stage = ShadowingStage.AWAITING,
                        errorTextRes = playbackErrorRes(segment.audio),
                        retryable = segment.audio !is MediaSource.Remote,
                    )
                }
                return@launch
            }
            val seekTo = pendingResumeMs ?: segment.startMs
            pendingResumeMs = null
            player.seekTo(seekTo)
            player.play()
            val endMs = segment.endMs
            if (endMs != null) {
                delay((endMs - segment.startMs).coerceAtLeast(0L))
                player.pause()
            } else {
                awaitCompletion()
            }
            if (currentStage() == ShadowingStage.DEMO_PLAYING) {
                updateSegment { it.copy(stage = ShadowingStage.AWAITING) }
            }
        }
    }

    /**
     * 录音结束后跑一次评测。三道前置：开关打开、有录音、当前句处于 RECORDED。
     * 重入由 [scoringJob] 挡住；新录音会取消旧任务。
     */
    private fun maybeScore() {
        if (!settings.scoringEnabled) return
        if (lowRam) {
            updateSegment { it.copy(scoring = ScoringUi.Unsupported) }
            return
        }
        val recording = currentRecording ?: return
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.stage != ShadowingStage.RECORDED) return
        if (current.scoring == ScoringUi.Scoring) return
        if (scoringJob?.isActive == true) return
        val index = current.index
        val text = segments.getOrNull(index)?.text ?: return
        updateSegment { it.copy(scoring = ScoringUi.Scoring) }
        scoringJob = viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            val outcome = withContext(Dispatchers.Default) { assess(recording, text) }
            applyOutcome(index, recording, outcome)
            // 性能门槛证据（B-20/B-11）：单句评分耗时，含解码与两个口音的对齐。
            Log.i(TAG, "score segment=$index took=${SystemClock.elapsedRealtime() - started}ms")
            scoringJob = null
        }
    }

    private fun assess(recording: RecordingResult, text: String): NormalizedOutcome? {
        val assessor = models.assessor() ?: return null
        return try {
            SentenceNormalizer.normalize(
                assessor.assessSentenceBoth(WavDecoder.decodeAs16k(recording.file), text),
            )
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "评分失败", e)
            NormalizedOutcome.Invalid(InvalidReason.UNKNOWN)
        }
    }

    private fun applyOutcome(index: Int, recording: RecordingResult, outcome: NormalizedOutcome?) {
        // 评分期间用户可能已换句或重录；只对仍在 RECORDED 的同一段落地。
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.index != index || current.stage != ShadowingStage.RECORDED) return
        if (currentRecording?.file != recording.file) return
        when (outcome) {
            null -> updateSegment { it.copy(scoring = ScoringUi.Unavailable) }
            is NormalizedOutcome.Invalid ->
                updateSegment { it.copy(scoring = ScoringUi.Invalid(outcome.reason)) }
            is NormalizedOutcome.Scored -> {
                updateSegment {
                    it.copy(
                        scoring = ScoringUi.Scored(
                            outcome.sentence,
                            AdvicePicker.pick(outcome.sentence.band, Random),
                        ),
                    )
                }
                persistScore(index, outcome.sentence)
            }
        }
    }

    /** 本版只写不读：历史数据仅供后续统计，不再回显到评分面板。 */
    private fun persistScore(index: Int, value: NormalizedSentence) {
        val articleId = remoteItemId ?: return
        val now = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            segmentScores.save(
                SegmentScore(
                    articleId = articleId,
                    segmentIndex = index,
                    sentenceScore = value.sentenceScore,
                    band = value.band,
                    words = value.words,
                    scoredAtMs = now,
                ),
            )
        }
    }

    private fun maybeAskEnable() {
        if (promptSeen) return
        if (settings.promptAnswered || settings.scoringEnabled) return
        promptSeen = true
        mutablePrompt.value = ScoringPrompt.AskEnable
    }

    fun onPromptEnable() {
        settings.setScoringEnabled(true)
        settings.setPromptAnswered()
        mutablePrompt.value =
            if (models.state.value is ModelState.Ready) null else ScoringPrompt.AskDownload
        maybeScore()
    }

    fun onPromptDismiss() {
        settings.setPromptAnswered()
        mutablePrompt.value = null
    }

    fun onPromptDownload() {
        mutablePrompt.value = null
        startModelDownload()
    }

    fun startModelDownload() {
        viewModelScope.launch { mutableDownloadOutcome.value = models.download() }
    }

    fun onDownloadOutcomeShown() {
        mutableDownloadOutcome.value = null
    }

    fun retryModelPrepare() {
        viewModelScope.launch(Dispatchers.IO) { models.prepare() }
    }

    private fun playbackErrorRes(source: MediaSource): Int {
        val error = player.state.value.error
        if (error != null) return error.messageRes()
        return if (source is MediaSource.Remote) {
            R.string.playback_error_network
        } else {
            R.string.playback_error_failed
        }
    }

    private suspend fun prepareAndWait(source: MediaSource): Boolean {
        player.prepare(source)
        val timeoutMs = if (source is MediaSource.Remote) {
            REMOTE_PREPARE_TIMEOUT_MS
        } else {
            PREPARE_TIMEOUT_MS
        }
        val prepared = withTimeoutOrNull(timeoutMs) {
            player.state.first {
                it.status == PlaybackStatus.PREPARED || it.status == PlaybackStatus.ERROR
            }
        } ?: return false
        return prepared.status == PlaybackStatus.PREPARED
    }

    private suspend fun awaitCompletion() {
        val durationMs = player.state.value.durationMs
        withTimeoutOrNull(durationMs.coerceAtLeast(1L) + COMPLETION_TIMEOUT_PADDING_MS) {
            player.state.first {
                it.status == PlaybackStatus.COMPLETED || it.status == PlaybackStatus.ERROR
            }
        }
    }

    private fun persist(index: Int, positionMs: Long, completed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { saveProgress(index, positionMs, completed) }
    }

    private fun saveProgress(index: Int, positionMs: Long, completed: Boolean) {
        val articleId = remoteItemId ?: return
        val now = System.currentTimeMillis()
        progressRepository.save(
            ArticleProgress(
                articleId = articleId,
                lastSegmentIndex = index,
                lastPositionMs = positionMs,
                completed = completed,
                lastPracticedAtMs = now,
                completedAtMs = if (completed) now else null,
            ),
        )
    }

    private fun currentStage(): ShadowingStage? {
        return (mutableState.value as? ShadowingUiState.Segment)?.stage
    }

    private fun updateSegment(transform: (ShadowingUiState.Segment) -> ShadowingUiState.Segment) {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        mutableState.value = transform(current)
    }

    private fun deleteRecording() {
        currentRecording?.file?.delete()
        currentRecording = null
    }

    class Factory(
        private val application: Application,
        private val source: ShadowingSource,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ShadowingViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ShadowingViewModel(application, source) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    private companion object {
        const val TAG = "Shadowing"
        const val MAX_RECORDING_MS = 30_000L
        const val MIN_RECORDING_MS = 500L
        const val PREPARE_TIMEOUT_MS = 5_000L
        const val REMOTE_PREPARE_TIMEOUT_MS = 20_000L
        const val COMPLETION_TIMEOUT_PADDING_MS = 5_000L
    }
}
