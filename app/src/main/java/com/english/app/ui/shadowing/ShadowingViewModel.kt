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
import com.english.app.data.progress.ShadowingSessionRecorder
import com.english.app.data.progress.articleProgressRepository
import com.english.app.data.progress.practiceEventRepository
import com.english.app.data.progress.segmentCompletionRepository
import com.english.app.data.progress.segmentScoreRepository
import com.english.app.data.wordbook.savedWordRepository
import com.english.app.data.pronunciation.ModelDownloadManager
import com.english.app.data.pronunciation.ModelDownloadState
import com.english.app.data.pronunciation.ModelState
import com.english.app.data.pronunciation.PronunciationProvider
import com.english.app.data.recorder.AudioRecordVoiceRecorder
import com.english.app.data.recorder.RecordingResult
import com.english.app.data.recorder.VoiceRecorder
import com.english.app.data.settings.PronSettings
import com.english.app.data.shadowing.ShadowingLoadError
import com.english.app.data.shadowing.ShadowingLoadResult
import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.MediaSource
import com.english.app.data.dictionary.DictionaryState
import com.english.app.data.dictionary.LookupOutcome
import com.english.app.domain.model.SavedWord
import com.english.app.domain.model.SegmentScore
import com.english.app.domain.model.ShadowingSegment
import com.english.app.domain.model.ShadowingSource
import com.english.app.domain.progress.SegmentCompletionRules
import com.english.app.domain.progress.ShadowingNavigation
import com.english.app.domain.progress.ShadowingProgressRules
import com.english.app.domain.progress.ShadowingResume
import com.english.app.domain.pronunciation.Accent
import com.english.app.domain.pronunciation.AdvicePicker
import com.english.app.domain.pronunciation.InvalidReason
import com.english.app.domain.pronunciation.NormalizedOutcome
import com.english.app.domain.pronunciation.NormalizedSentence
import com.english.app.domain.pronunciation.SentenceNormalizer
import com.english.app.domain.pronunciation.WavDecoder
import com.english.app.domain.recording.SilenceDecision
import com.english.app.domain.recording.SilenceDetector
import com.english.app.domain.shadowing.AutoReplayRule
import com.english.app.domain.shadowing.ShadowingResult
import com.english.app.domain.shadowing.ShadowingResultCalculator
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
        val scoring: ScoringUi = ScoringUi.Idle,
        val segments: List<SegmentUi> = emptyList(),
        val precheck: ScoringPrecheck = ScoringPrecheck.Idle,
    ) : ShadowingUiState
}

/** 进入选段后的可评性预检查状态；[Unavailable] 表示启动自检失败，评分整体不可用。 */
sealed interface ScoringPrecheck {
    data object Idle : ScoringPrecheck
    data object Checking : ScoringPrecheck
    data class Ready(val skippedWords: Int) : ScoringPrecheck
    data class Failed(val reason: InvalidReason) : ScoringPrecheck
    data object Unavailable : ScoringPrecheck
}

enum class ShadowingStage { DEMO_PLAYING, AWAITING, RECORDING, RECORDED, REPLAYING, ALL_DONE }

/** 结束前提示用的未完成选段；文本随提示一起定格，避免弹窗期间列表变化。 */
data class IncompleteSegment(val index: Int, val text: String)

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
    private val voiceRecorder: VoiceRecorder = AudioRecordVoiceRecorder()
    private val sessionRecorder = ShadowingSessionRecorder(
        articleId = remoteItemId,
        progressRepository = progressRepository,
        completionRepository = segmentCompletionRepository(application),
        eventRepository = practiceEventRepository(application),
    )

    private var segments: List<ShadowingSegment> = emptyList()
    private val sessionScores = LinkedHashMap<Int, Int>()
    private var currentIndex = 0
    private var pendingResumeMs: Long? = null
    private var currentRecording: RecordingResult? = null
    private var autoReplayedKey: String? = null
    private var segmentJob: Job? = null
    private var replayJob: Job? = null
    private var recordTimeoutJob: Job? = null

    private val models = PronunciationProvider.models(application)
    private val settings = PronSettings.create(application)
    private val segmentScores: SegmentScoreRepository = segmentScoreRepository(application)
    private val savedWords = savedWordRepository(application)
    private val dictionary = com.english.app.data.dictionary.DictionaryManager.get(application)
    val dictionaryState: kotlinx.coroutines.flow.StateFlow<com.english.app.data.dictionary.DictionaryState> =
        dictionary.state
    val modelState: StateFlow<ModelState> = models.state
    private val downloadManager = ModelDownloadManager.get(application)
    val modelDownloadState: StateFlow<ModelDownloadState> = downloadManager.state
    val amplitude: StateFlow<Int> = voiceRecorder.amplitude
    private val mutablePrompt = MutableStateFlow<ScoringPrompt?>(null)
    val prompt: StateFlow<ScoringPrompt?> = mutablePrompt.asStateFlow()
    private val mutableCompletion = MutableStateFlow<ShadowingResult?>(null)
    val completionResult: StateFlow<ShadowingResult?> = mutableCompletion.asStateFlow()
    private val mutableFinishPrompt = MutableStateFlow<List<IncompleteSegment>?>(null)
    val finishPrompt: StateFlow<List<IncompleteSegment>?> = mutableFinishPrompt.asStateFlow()
    private var completionJob: Job? = null
    private var promptSeen = false
    private var scoringJob: Job? = null
    private var precheckJob: Job? = null
    private var selfCheckDone = false
    private var recordLevelJob: Job? = null
    private var recordPermissionGranted = false
    private var pendingAutoRecord = false
    private var autoRecordedIndex: Int? = null

    /** 设置页开关：示范音频播完后是否自动开始录音。 */
    val autoRecordEnabled: Boolean
        get() = settings.autoRecordEnabled

    /** 低内存设备（<4 GB 的 low-RAM 标记）不加载模型，直接给出「本机不支持评分」。 */
    private val lowRam = application.getSystemService(ActivityManager::class.java).isLowRamDevice

    init {
        load()
        if (!lowRam && models.isInstalled()) {
            viewModelScope.launch(Dispatchers.IO) { models.prepare() }
        }
        viewModelScope.launch {
            models.state.collect {
                if (it is ModelState.Ready) {
                    maybeScore()
                    runSelfCheckIfNeeded()
                }
            }
        }
        viewModelScope.launch {
            downloadManager.state.collect { if (it is ModelDownloadState.Completed) models.prepare() }
        }
        // 兜底：任何路径留下「Scoring 但无活动任务」都在 1s 内复位，避免永久卡在评分中。
        viewModelScope.launch {
            while (true) {
                delay(SCORING_WATCHDOG_INTERVAL_MS)
                val segment = mutableState.value as? ShadowingUiState.Segment ?: continue
                if (segment.scoring == ScoringUi.Scoring && scoringJob?.isActive != true) {
                    Log.w(TAG, "watchdog: Scoring 状态无活动任务，复位 Idle segment=${segment.index}")
                    updateSegment { it.copy(scoring = ScoringUi.Idle) }
                }
            }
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
        stopPlaybackAndTimers()
        cancelScoring()
        deleteRecording()
        autoReplayedKey = null

        val file = File(
            getApplication<Application>().cacheDir,
            "shadowing/attempt_${System.currentTimeMillis()}.wav",
        )
        if (voiceRecorder.start(file)) {
            updateSegment {
                it.copy(
                    stage = ShadowingStage.RECORDING,
                    errorTextRes = null,
                    permissionDenied = false,
                    scoring = ScoringUi.Idle,
                )
            }
            pendingAutoRecord = false
            startSilenceDetection()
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
                )
            }
        }
    }

    fun onRecordStop() {
        if (currentStage() != ShadowingStage.RECORDING) return
        recordTimeoutJob?.cancel()
        recordTimeoutJob = null
        recordLevelJob?.cancel()
        recordLevelJob = null

        val result = voiceRecorder.stop()
        val tooShort = result != null && result.durationMs < MIN_RECORDING_MS
        if (result == null || tooShort) {
            result?.file?.delete()
            deleteRecording()
            updateSegment {
                it.copy(
                    stage = ShadowingStage.AWAITING,
                    errorTextRes = R.string.shadowing_error_too_short,
                )
            }
            return
        }
        currentRecording = result
        updateSegment { it.copy(stage = ShadowingStage.RECORDED, errorTextRes = null) }
        val key = result.file.path
        if (AutoReplayRule.shouldAutoReplay(settings.autoReplayEnabled, key, autoReplayedKey)) {
            autoReplayedKey = key
            onReplayRecording()
        }
        sessionRecorder.recordingSucceeded(currentIndex)
        SegmentCompletionRules.recordingCompletionMode(
            scoringEnabled = settings.scoringEnabled,
            scoringAvailable = scoringAvailable(),
        )?.let { mode ->
            sessionRecorder.markCompleted(currentIndex, mode)
            publishSegments()
        }
        maybeScore()
    }

    fun onPermissionDenied() {
        recordPermissionGranted = false
        pendingAutoRecord = false
        updateSegment {
            it.copy(
                errorTextRes = R.string.shadowing_error_permission,
                permissionDenied = true,
            )
        }
    }

    /** Activity 权限结果：授权后补触发等待中的自动录音；拒绝只影响自动流程。 */
    fun onRecordPermissionResult(granted: Boolean) {
        recordPermissionGranted = granted
        if (!granted) {
            pendingAutoRecord = false
            return
        }
        if (pendingAutoRecord && currentStage() == ShadowingStage.AWAITING) {
            pendingAutoRecord = false
            onRecordStart()
        }
    }

    /** 单词音标（不带斜杠）；评分有采用口音音素时优先使用，否则按需 G2P。 */
    fun wordIpa(word: String, accent: Accent): String {
        val scored = (mutableState.value as? ShadowingUiState.Segment)?.scoring
        if (scored is ScoringUi.Scored && scored.value.accents.used == accent) {
            val view = scored.value.words.firstOrNull { it.word.equals(word, ignoreCase = true) }
            if (view != null && view.phones.isNotEmpty()) {
                return view.phones.joinToString("") { it.phone }
            }
        }
        return models.assessor()?.wordPhones(word, accent).orEmpty().joinToString("")
    }

    fun isWordSaved(word: String): Boolean = savedWords.isSaved(word)

    /** 查词（IO）：未就绪/下载中/失败/未命中由 [LookupOutcome] 区分。 */
    suspend fun lookupMeaning(word: String): LookupOutcome = withContext(Dispatchers.IO) {
        dictionary.lookup(word)
    }

    fun ensureDictionaryReady() {
        dictionary.ensureReady()
    }

    /** 收藏/取消收藏，返回操作后的收藏状态；释义留空，由 2.11.0 词典回填。 */
    fun toggleSavedWord(word: String): Boolean {
        if (savedWords.isSaved(word)) {
            savedWords.delete(word)
            return false
        }
        savedWords.save(
            SavedWord(
                word = word.lowercase(),
                ipaGb = wordIpa(word, Accent.EnGb),
                ipaUs = wordIpa(word, Accent.EnUs),
                meaning = "",
                sourceArticleId = remoteItemId,
                createdAtMs = System.currentTimeMillis(),
            ),
        )
        viewModelScope.launch(Dispatchers.IO) {
            val meaning = (dictionary.lookup(word) as? LookupOutcome.Found)?.meaning.orEmpty()
            if (meaning.isNotEmpty()) savedWords.updateMeaningIfEmpty(word, meaning)
        }
        return true
    }

    /** 示范播完进入 AWAITING 后触发一次；同一段只触发一次，切句/手动录音会重置。 */
    private fun maybeAutoRecord(index: Int) {
        if (!settings.autoRecordEnabled) return
        if (currentStage() != ShadowingStage.AWAITING) return
        if (autoRecordedIndex == index) return
        autoRecordedIndex = index
        if (!recordPermissionGranted) {
            pendingAutoRecord = true
            return
        }
        onRecordStart()
    }

    /** 每 200ms 一帧的 RMS 电平喂给静音检测；停止语义与手动停止共用收尾路径。 */
    private fun startSilenceDetection() {
        val detector = SilenceDetector()
        recordLevelJob?.cancel()
        recordLevelJob = viewModelScope.launch {
            voiceRecorder.levels.collect { level ->
                if (currentStage() != ShadowingStage.RECORDING) return@collect
                when (detector.onFrame(level)) {
                    SilenceDecision.CONTINUE -> Unit
                    SilenceDecision.STOP_NO_SPEECH -> stopRecordingWithoutSpeech()
                    SilenceDecision.STOP_COMPLETE,
                    SilenceDecision.STOP_MAX_DURATION,
                    -> onRecordStop()
                }
            }
        }
    }

    private fun stopRecordingWithoutSpeech() {
        if (currentStage() != ShadowingStage.RECORDING) return
        recordTimeoutJob?.cancel()
        recordTimeoutJob = null
        recordLevelJob?.cancel()
        recordLevelJob = null
        voiceRecorder.cancel()
        deleteRecording()
        updateSegment {
            it.copy(
                stage = ShadowingStage.AWAITING,
                errorTextRes = R.string.pron_no_speech,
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

    fun onSegmentSelected(index: Int) {
        if (mutableState.value !is ShadowingUiState.Segment) return
        if (index !in segments.indices) return
        if (index == currentIndex) return
        cancelSegmentWork()
        pendingResumeMs = null
        currentIndex = index
        sessionRecorder.savePosition(index, segments[index].startMs)
        startSegment()
    }

    fun onPrevious() {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.stage == ShadowingStage.ALL_DONE) return
        if (!ShadowingNavigation.canGoPrevious(current.index)) return
        cancelSegmentWork()
        currentIndex = ShadowingNavigation.previousIndex(currentIndex)
        sessionRecorder.savePosition(currentIndex, 0L)
        startSegment()
    }

    fun onNext() {
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.stage == ShadowingStage.ALL_DONE) return
        if (ShadowingNavigation.isLast(currentIndex, segments.size)) {
            if (current.stage != ShadowingStage.RECORDED) return
            if (current.scoring == ScoringUi.Scoring) return
            val missing = SegmentCompletionRules.missingIndices(
                totalSegments = segments.size,
                completedIndices = sessionRecorder.completedIndices,
            )
            if (missing.isEmpty()) {
                completeArticle()
            } else {
                mutableFinishPrompt.value = missing.map {
                    IncompleteSegment(it, segments[it].text)
                }
            }
            return
        }
        cancelSegmentWork()
        currentIndex += 1
        sessionRecorder.savePosition(currentIndex, segments[currentIndex].startMs)
        startSegment()
    }

    fun confirmFinish() {
        mutableFinishPrompt.value = null
        completeArticle()
    }

    fun dismissFinishPrompt() {
        mutableFinishPrompt.value = null
    }

    /** 一次性完成事件：Activity 消费结果前调用，防止重建重复处理。 */
    fun onCompletionHandled() {
        mutableCompletion.value = null
    }

    /** 先落库完成标记（不可取消），再发布结果；完成页打开时数据已可查询。 */
    private fun completeArticle() {
        if (completionJob?.isActive == true) return
        mutableFinishPrompt.value = null
        cancelSegmentWork()
        updateSegment { it.copy(stage = ShadowingStage.ALL_DONE, errorTextRes = null) }
        val lastIndex = currentIndex
        completionJob = viewModelScope.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                sessionRecorder.completeArticle(lastIndex)
            }
            mutableCompletion.value = ShadowingResultCalculator.calculate(
                segments,
                sessionScores,
            )
        }
    }

    /** 停播放与采集相关定时器；不动评分与录音文件。 */
    private fun stopPlaybackAndTimers() {
        segmentJob?.cancel()
        segmentJob = null
        replayJob?.cancel()
        replayJob = null
        recordTimeoutJob?.cancel()
        recordTimeoutJob = null
        recordLevelJob?.cancel()
        recordLevelJob = null
        pendingAutoRecord = false
        player.pause()
    }

    /** 停采集：含取消录音与删除录音文件、取消预检查。 */
    private fun stopCaptureAndPlayback() {
        stopPlaybackAndTimers()
        precheckJob?.cancel()
        precheckJob = null
        voiceRecorder.cancel()
        deleteRecording()
    }

    /** 换句/完成/真正离开的全停语义。 */
    private fun cancelSegmentWork() {
        stopCaptureAndPlayback()
        cancelScoring()
    }

    /** 取消在途评分并复位 ScoringUi；无在途任务时无操作。 */
    private fun cancelScoring() {
        val job = scoringJob ?: return
        scoringJob = null
        job.cancel()
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.scoring == ScoringUi.Scoring) {
            updateSegment { it.copy(scoring = ScoringUi.Idle) }
        }
        Log.i(TAG, "scoring canceled segment=${current.index}")
    }

    fun onScreenStopped() {
        val positionMs = player.currentPositionMs()
        stopPlaybackAndTimers()
        if (currentStage() != ShadowingStage.ALL_DONE) {
            sessionRecorder.savePosition(currentIndex, positionMs)
        }
        when (currentStage()) {
            ShadowingStage.RECORDING -> {
                voiceRecorder.cancel()
                deleteRecording()
                updateSegment { it.copy(stage = ShadowingStage.AWAITING, errorTextRes = null) }
            }
            ShadowingStage.DEMO_PLAYING, ShadowingStage.REPLAYING ->
                updateSegment { it.copy(stage = ShadowingStage.AWAITING, errorTextRes = null) }
            else -> Unit // AWAITING / RECORDED / ALL_DONE 保持
        }
    }

    /** 真正离开（finishing/显式跳转）：全停 + 取消评分 + 复位，不留在途/旧结果。 */
    fun onUserLeaving() {
        val positionMs = player.currentPositionMs()
        cancelSegmentWork()
        if (currentStage() != ShadowingStage.ALL_DONE) {
            sessionRecorder.savePosition(currentIndex, positionMs)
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
        cancelSegmentWork()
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
                        segments = segmentItems(),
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

    /** 读取已存进度；已完成文章在此重置为未完成并从第 1 段开始，同时清空选段完成状态。 */
    private fun applyProgress(loaded: List<ShadowingSegment>): ShadowingResume {
        val articleId = remoteItemId
        if (articleId == null) {
            sessionRecorder.load(loaded.size)
            return ShadowingResume(0, 0L, false)
        }
        val resume = ShadowingProgressRules.resume(
            progress = progressRepository.get(articleId),
            lastSegmentIndex = loaded.lastIndex,
        )
        if (resume.reset) {
            sessionRecorder.resetAndLoad(loaded.size)
        } else {
            sessionRecorder.load(loaded.size)
            sessionRecorder.savePosition(resume.index, resume.positionMs)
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
                scoring = ScoringUi.Idle,
                precheck = if (selfCheckDone && precheckUnavailable) {
                    ScoringPrecheck.Unavailable
                } else {
                    ScoringPrecheck.Checking
                },
            )
        }
        precheck(segment.text)
        maybeAskEnable()
        segmentJob = viewModelScope.launch {
            if (!prepareAndWait(segment.audio)) {
                updateSegment {
                    it.copy(
                        stage = ShadowingStage.AWAITING,
                        errorTextRes = playbackErrorRes(segment.audio),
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
                maybeAutoRecord(index)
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
            try {
                val started = SystemClock.elapsedRealtime()
                val outcome = withContext(Dispatchers.Default) { assess(recording, text) }
                applyOutcome(index, recording, outcome)
                // 性能门槛证据（B-20/B-11）：单句评分耗时，含解码与两个口音的对齐。
                Log.i(TAG, "score segment=$index took=${SystemClock.elapsedRealtime() - started}ms")
            } finally {
                scoringJob = null
            }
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
        // 评分期间用户可能已换句、重录或回放；只对同一段、同一录音、且仍在该段录音/回放阶段落地。
        val current = mutableState.value as? ShadowingUiState.Segment ?: return
        if (current.index != index) return
        if (current.stage != ShadowingStage.RECORDED &&
            current.stage != ShadowingStage.REPLAYING
        ) {
            return
        }
        if (currentRecording?.file != recording.file) return
        when (outcome) {
            null -> {
                updateSegment { it.copy(scoring = ScoringUi.Unavailable) }
                sessionRecorder.markCompleted(index, CompletionMode.RECORD)
                publishSegments()
            }
            is NormalizedOutcome.Invalid -> {
                updateSegment { it.copy(scoring = ScoringUi.Invalid(outcome.reason)) }
                SegmentCompletionRules.invalidCompletionMode(outcome.reason)?.let { mode ->
                    sessionRecorder.markCompleted(index, mode)
                    publishSegments()
                }
            }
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
                sessionRecorder.markCompleted(index, CompletionMode.SCORE)
                sessionScores[index] = outcome.sentence.sentenceScore
                publishSegments()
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

    private fun scoringAvailable(): Boolean = !lowRam && models.assessor() != null

    private var precheckUnavailable = false

    /** 录音前预生成音素：失败/部分跳过在进入选段时就提示，不必等录完才发现。 */
    private fun precheck(text: String) {
        if (lowRam) return
        val index = currentIndex
        val assessor = models.assessor()
        if (assessor == null) {
            updateSegment {
                if (it.index == index) it.copy(precheck = ScoringPrecheck.Idle) else it
            }
            return
        }
        precheckJob?.cancel()
        precheckJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { assessor.precheck(text) }
            updateSegment {
                if (it.index != index) {
                    it
                } else {
                    it.copy(
                        precheck = when {
                            precheckUnavailable -> ScoringPrecheck.Unavailable
                            result.failure != null -> ScoringPrecheck.Failed(result.failure)
                            result.skippedWords > 0 -> ScoringPrecheck.Ready(result.skippedWords)
                            else -> ScoringPrecheck.Ready(0)
                        },
                    )
                }
            }
        }
    }

    /** 模型就绪后只跑一次：固定语料都不可生成音素时明确标注评分不可用。 */
    private fun runSelfCheckIfNeeded() {
        if (selfCheckDone || lowRam) return
        val assessor = models.assessor() ?: return
        selfCheckDone = true
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) { assessor.selfCheck() }
            precheckUnavailable = !ok
            if (!ok) {
                Log.w(TAG, "评分自检失败：vocab 或 eSpeak 数据不可用")
                updateSegment { it.copy(precheck = ScoringPrecheck.Unavailable) }
            }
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
        prepareModel()
    }

    /** 用户确认后从 assets 首拷模型；失败可重复调用（单飞闸门串行化）。 */
    fun prepareModel() {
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

    private fun segmentItems(): List<SegmentUi> =
        SegmentOverviews.build(segments, sessionRecorder.completedModes())

    private fun publishSegments() {
        updateSegment { it.copy(segments = segmentItems()) }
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
        const val SCORING_WATCHDOG_INTERVAL_MS = 1_000L
    }
}
