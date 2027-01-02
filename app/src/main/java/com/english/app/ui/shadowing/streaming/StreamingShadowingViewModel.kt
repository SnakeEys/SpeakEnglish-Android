package com.english.app.ui.shadowing.streaming

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.media.AudioManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.english.app.R
import com.english.app.data.asr.VoskModelFiles
import com.english.app.data.asr.VoskModelManager
import com.english.app.data.asr.VoskModelState
import com.english.app.data.asr.VoskStreamingAsr
import com.english.app.data.audio.AudioPcmDecoder
import com.english.app.data.audio.HeadphoneDetector
import com.english.app.data.audio.StreamingCaptureEngine
import com.english.app.data.library.ArticleRepository
import com.english.app.data.library.CacheFiles
import com.english.app.data.library.RemoteLibraryRepository
import com.english.app.data.net.HttpBinaryFetcher
import com.english.app.data.net.NetworkStatus
import com.english.app.data.shadowing.ShadowingLoadResult
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ShadowingSegment
import com.english.app.domain.pronunciation.WordTokenizer
import com.english.app.domain.shadowing.streaming.AsrResult
import com.english.app.domain.shadowing.streaming.ReferenceMatcher
import com.english.app.domain.shadowing.streaming.ShadowingCompletionDetector
import com.english.app.domain.shadowing.streaming.StreamingAsr
import com.english.app.domain.shadowing.streaming.StreamingCountdownPolicy
import com.english.app.domain.shadowing.streaming.StreamingSessionPlanner
import com.english.app.ui.shadowing.shadowingMessageRes
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

enum class Phase { PREPARING, COUNTDOWN, PLAYING, TAIL, ENDED }

sealed interface StreamingUiState {
    data object Loading : StreamingUiState
    data class LoadError(val messageRes: Int) : StreamingUiState
    data object NeedHeadphone : StreamingUiState
    data object NeedPermission : StreamingUiState
    data object PieceCompleted : StreamingUiState
    data class ModelNotReady(val model: VoskModelState) : StreamingUiState
    data class Session(
        val index: Int,
        val total: Int,
        val text: String,
        val greenWords: Set<Int>,
        val phase: Phase,
        val errorRes: Int?,
        val countdownSeconds: Int = 0,
        /** 跟读完成后自动进入下一段的倒计时秒数；0 表示未在倒计时。 */
        val autoNextSeconds: Int = 0,
    ) : StreamingUiState
}

/** 耳机流式影子跟读状态机：内容加载 → 权限/耳机/模型准备 → 倒计时 → 双音轨会话 → 逐词变绿。 */
class StreamingShadowingViewModel(
    application: Application,
    private val itemId: String,
) : AndroidViewModel(application) {

    private val app: Application = application
    private val remoteRepository = RemoteLibraryRepository(application.filesDir)
    private val articleRepository = ArticleRepository(application.filesDir)
    private val networkStatus = NetworkStatus(application)
    private val modelManager = VoskModelManager.get(application)
    private val audioManager = application.getSystemService(AudioManager::class.java)
    private val headphoneDetector = HeadphoneDetector(audioManager)
    private val binaryFetcher = HttpBinaryFetcher()

    private val mutableState = MutableStateFlow<StreamingUiState>(StreamingUiState.Loading)
    val state: StateFlow<StreamingUiState> = mutableState.asStateFlow()

    val totalSegments: Int get() = segments.size

    private var loadJob: Job? = null
    private var modelJob: Job? = null
    private var countdownJob: Job? = null
    private var tailJob: Job? = null
    private var autoNextJob: Job? = null
    private var segments: List<ShadowingSegment> = emptyList()
    private var currentIndex = 0
    private var pcmCache: ShortArray? = null
    private var pcmCachePath: String? = null

    @Volatile
    private var engine: StreamingCaptureEngine? = null

    @Volatile
    private var asr: StreamingAsr? = null

    @Volatile
    private var matcher: ReferenceMatcher? = null

    @Volatile
    private var sessionToken = 0

    init {
        load()
    }

    fun reload() {
        load()
    }

    private fun load() {
        if (loadJob?.isActive == true) return
        mutableState.value = StreamingUiState.Loading
        loadJob = viewModelScope.launch {
            val item = remoteRepository.findCachedItem(itemId)
            if (!networkStatus.isOnline() && (item == null || !articleRepository.isFullyCached(item))) {
                mutableState.value = StreamingUiState.LoadError(R.string.shadowing_error_offline_no_cache)
                return@launch
            }
            when (val result = remoteRepository.loadShadowing(itemId)) {
                ShadowingLoadResult.Empty -> {
                    mutableState.value = StreamingUiState.LoadError(R.string.shadowing_lesson_list_empty)
                }
                is ShadowingLoadResult.Failure -> {
                    mutableState.value =
                        StreamingUiState.LoadError(result.error.shadowingMessageRes())
                }
                is ShadowingLoadResult.Success -> {
                    segments = result.segments
                    currentIndex = 0
                    mutableState.value = sessionState(
                        greenWords = emptySet(),
                        phase = Phase.ENDED,
                        errorRes = null,
                    )
                    startSession()
                }
            }
        }
    }

    // ---------- 对外控制 ----------

    fun startSession(showCountdown: Boolean = true) {
        val segment = segments.getOrNull(currentIndex) ?: return
        modelManager.refresh()
        if (!checkReady()) return
        countdownJob?.cancel()
        tailJob?.cancel()
        val token = ++sessionToken
        mutableState.value = sessionState(
            greenWords = emptySet(),
            phase = Phase.PREPARING,
            errorRes = null,
        )
        countdownJob = viewModelScope.launch {
            val prepared = prepareSession(segment, token) ?: return@launch
            if (token != sessionToken) {
                withContext(Dispatchers.IO) { prepared.asr.close() }
                return@launch
            }
            if (showCountdown) {
                for (seconds in COUNTDOWN_SECONDS downTo 1) {
                    updateSession { it.copy(phase = Phase.COUNTDOWN, countdownSeconds = seconds) }
                    delay(1000L)
                    if (token != sessionToken) {
                        withContext(Dispatchers.IO) { prepared.asr.close() }
                        return@launch
                    }
                }
            }
            runPrepared(prepared, token)
        }
    }

    fun endSession() {
        viewModelScope.launch {
            if (isLastSegment()) {
                completePiece()
            } else {
                stopSession()
                updateSession { it.copy(phase = Phase.ENDED, countdownSeconds = 0, autoNextSeconds = 0) }
            }
        }
    }

    fun restart() {
        viewModelScope.launch { switchTo(currentIndex) }
    }

    fun previous() {
        viewModelScope.launch { switchTo(currentIndex - 1) }
    }

    fun next() {
        viewModelScope.launch { switchTo(currentIndex + 1) }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            startSession()
        } else {
            mutableState.value = StreamingUiState.NeedPermission
        }
    }

    /** 模型下载/安装入口：失败后可重复调用，由 manager 单飞防并发（与精听跟读模型准备重试一致）。 */
    fun downloadModel() {
        modelManager.refresh()
        if (modelManager.state.value == VoskModelState.Ready) {
            onModelReady()
            return
        }
        if (modelJob?.isActive != true) {
            modelJob = viewModelScope.launch {
                modelManager.state.collect { state ->
                    if (mutableState.value is StreamingUiState.ModelNotReady) {
                        mutableState.value = StreamingUiState.ModelNotReady(state)
                    }
                    if (state == VoskModelState.Ready) {
                        onModelReady()
                        modelJob?.cancel()
                    }
                }
            }
        }
        modelManager.download()
    }

    private fun onModelReady() {
        if (segments.isEmpty() || mutableState.value !is StreamingUiState.ModelNotReady) return
        mutableState.value = sessionState(
            greenWords = emptySet(),
            phase = Phase.ENDED,
            errorRes = null,
        )
        startSession()
    }

    /** 耳机断开：进行中的会话立即停止并提示。 */
    fun onHeadphoneLost() {
        val session = mutableState.value as? StreamingUiState.Session ?: return
        if (session.phase == Phase.ENDED) return
        viewModelScope.launch {
            stopSession()
            updateSession {
                it.copy(
                    phase = Phase.ENDED,
                    errorRes = R.string.streaming_headphone_lost,
                    countdownSeconds = 0,
                    autoNextSeconds = 0,
                )
            }
        }
    }

    /** 切后台：停止会话，不自动恢复。 */
    fun onScreenStopped() {
        viewModelScope.launch {
            stopSession()
            updateSession { it.copy(phase = Phase.ENDED, countdownSeconds = 0, autoNextSeconds = 0) }
        }
    }

    override fun onCleared() {
        runBlocking {
            stopSession()
            pcmCache = null
            pcmCachePath = null
        }
        super.onCleared()
    }

    // ---------- 内部 ----------

    private suspend fun switchTo(target: Int, showCountdown: Boolean = true) {
        if (segments.isEmpty()) return
        val index = target.coerceIn(0, segments.lastIndex)
        currentIndex = index
        stopSession()
        if (segments.getOrNull(index) == null) return
        mutableState.value = sessionState(
            greenWords = emptySet(),
            phase = Phase.ENDED,
            errorRes = null,
        )
        startSession(showCountdown)
    }

    private fun checkReady(): Boolean {
        if (!hasRecordPermission()) {
            mutableState.value = StreamingUiState.NeedPermission
            return false
        }
        if (!headphoneDetector.hasHeadphoneOutput()) {
            mutableState.value = StreamingUiState.NeedHeadphone
            return false
        }
        val modelState = modelManager.state.value
        if (modelState != VoskModelState.Ready) {
            mutableState.value = StreamingUiState.ModelNotReady(modelState)
            return false
        }
        return true
    }

    private fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private data class PreparedSession(
        val slice: ShortArray,
        val captureFrames: Int,
        val demoFrames: Int,
        val asr: StreamingAsr,
        val matcher: ReferenceMatcher,
    )

    /** 倒计时之前完成解码与识别器初始化，避免倒计时结束后仍等待准备。 */
    private suspend fun prepareSession(segment: ShadowingSegment, token: Int): PreparedSession? {
        Log.i(TAG, "prepare start index=$currentIndex")
        val pcm = withContext(Dispatchers.IO) { ensurePcm(segment) }
        if (token != sessionToken) return null
        if (pcm == null) {
            updateSession { it.copy(phase = Phase.ENDED, errorRes = R.string.playback_error_network) }
            return null
        }
        val range = StreamingSessionPlanner.sampleRange(segment.startMs, segment.endMs, pcm.size)
        if (range.isEmpty()) {
            updateSession { it.copy(phase = Phase.ENDED, errorRes = R.string.playback_error_failed) }
            return null
        }
        val slice = pcm.copyOfRange(range.first, range.last + 1)
        val captureFrames = StreamingSessionPlanner.captureFrames(range)
        val demoFrames = (slice.size + StreamingSessionPlanner.FRAME_SAMPLES - 1) /
            StreamingSessionPlanner.FRAME_SAMPLES
        val matcher = ReferenceMatcher(WordTokenizer.tokenize(segment.text))
        val createdAsr: StreamingAsr? = withContext(Dispatchers.IO) {
            try {
                VoskStreamingAsr(VoskModelFiles.modelDir(app.filesDir), segment.text)
            } catch (e: Exception) {
                Log.w(TAG, "asr init failed", e)
                null
            }
        }
        if (createdAsr == null) {
            updateSession { it.copy(phase = Phase.ENDED, errorRes = R.string.playback_error_failed) }
            return null
        }
        Log.i(TAG, "prepare done slice=${slice.size} frames=$captureFrames")
        return PreparedSession(slice, captureFrames, demoFrames, createdAsr, matcher)
    }

    private suspend fun runPrepared(prepared: PreparedSession, token: Int) {
        val captureFrames = prepared.captureFrames
        val source = headphoneDetector.preferredRecordSource()
        val completion = ShadowingCompletionDetector()
        val started = withContext(Dispatchers.IO) {
            try {
                val createdEngine = StreamingCaptureEngine { frame, _ ->
                    if (token != sessionToken) return@StreamingCaptureEngine
                    val results = prepared.asr.accept(frame, frame.size)
                    applyAsrResults(prepared.matcher, results)
                    val frameNo = frameCounter.incrementAndGet()
                    val hasWords = results.any { it.words.isNotEmpty() }
                    val demoDone = frameNo >= prepared.demoFrames
                    if (completion.onFrame(hasWords, demoDone)) {
                        viewModelScope.launch { onSegmentCompleted(token) }
                    }
                    if (frameNo >= captureFrames) {
                        viewModelScope.launch { completeSession(token) }
                    }
                }
                frameCounter.set(0)
                engine = createdEngine
                asr = prepared.asr
                matcher = prepared.matcher
                createdEngine.start(prepared.slice, captureFrames, source)
                Log.i(TAG, "session start index=$currentIndex frames=$captureFrames source=$source")
                true
            } catch (e: Exception) {
                Log.w(TAG, "session start failed", e)
                engine = null
                asr = null
                matcher = null
                prepared.asr.close()
                false
            }
        }
        if (!started) {
            updateSession { it.copy(phase = Phase.ENDED, errorRes = R.string.shadowing_error_recorder) }
            return
        }
        if (token != sessionToken) {
            withContext(Dispatchers.IO) {
                engine?.stop()
                engine = null
                asr?.close()
                asr = null
                matcher = null
            }
            return
        }
        updateSession { it.copy(phase = Phase.PLAYING, countdownSeconds = 0) }
        val demoMs = prepared.slice.size * 1000L / StreamingSessionPlanner.SAMPLE_RATE
        tailJob = viewModelScope.launch {
            delay(demoMs)
            if (token != sessionToken) return@launch
            val current = mutableState.value as? StreamingUiState.Session ?: return@launch
            if (current.phase == Phase.PLAYING) {
                updateSession { it.copy(phase = Phase.TAIL) }
            }
        }
    }

    private val frameCounter = java.util.concurrent.atomic.AtomicInteger(0)

    private fun completeSession(token: Int) {
        if (token != sessionToken) return
        if (autoNextJob?.isActive == true) return
        finishCapture()
        if (token == sessionToken && autoNextJob?.isActive != true) {
            if (isLastSegment()) {
                viewModelScope.launch { completePiece() }
            } else {
                updateSession { it.copy(phase = Phase.ENDED, countdownSeconds = 0, autoNextSeconds = 0) }
            }
        }
    }

    /** VAD 判定本段读完：先收敛已识别词，再倒计时进入下一段；已是最后一段则直接结束。 */
    private fun onSegmentCompleted(token: Int) {
        if (token != sessionToken) return
        Log.i(TAG, "vad completed index=$currentIndex total=${segments.size}")
        finishCapture()
        if (token != sessionToken) return
        if (currentIndex >= segments.lastIndex) {
            viewModelScope.launch { completePiece() }
            return
        }
        autoNextJob?.cancel()
        autoNextJob = viewModelScope.launch {
            for (seconds in AUTO_NEXT_SECONDS downTo 1) {
                if (token != sessionToken) return@launch
                updateSession {
                    it.copy(phase = Phase.ENDED, countdownSeconds = 0, autoNextSeconds = seconds)
                }
                Log.i(TAG, "auto next countdown=$seconds index=$currentIndex")
                delay(1000L)
            }
            if (token != sessionToken) return@launch
            autoNextJob = null
            Log.i(TAG, "auto next start index=${currentIndex + 1}")
            switchTo(
                currentIndex + 1,
                showCountdown = StreamingCountdownPolicy.showsStartCountdown(isAutoNext = true),
            )
        }
    }

    private fun isLastSegment(): Boolean =
        segments.isNotEmpty() && currentIndex >= segments.lastIndex

    /** 全篇完成：仅在最后一段 VAD 完成 / 尾部窗口到期 / 手动结束时调用，只进入一次终态。 */
    private suspend fun completePiece() {
        if (mutableState.value is StreamingUiState.PieceCompleted) return
        stopSession()
        mutableState.value = StreamingUiState.PieceCompleted
        Log.i(TAG, "piece completed")
    }

    /** 停止采集引擎并把识别器尾部结果并入着色。 */
    private fun finishCapture() {
        val currentEngine = engine
        engine = null
        val currentAsr = asr
        asr = null
        val currentMatcher = matcher
        matcher = null
        currentEngine?.stop()
        if (currentAsr != null && currentMatcher != null) {
            val tailResults = currentAsr.finish()
            applyAsrResults(currentMatcher, tailResults)
            currentAsr.close()
        }
    }

    private fun applyAsrResults(target: ReferenceMatcher, results: List<AsrResult>) {
        if (results.isEmpty()) return
        val newlyGreen = ArrayList<Int>()
        for (result in results) {
            for (word in result.words) {
                newlyGreen += target.onRecognized(word.word, word.confidence)
            }
        }
        if (newlyGreen.isEmpty()) return
        Log.i(TAG, "GREEN idx=${newlyGreen.joinToString(",")}")
        val added = newlyGreen.toSet()
        mutableState.update { state ->
            when (state) {
                is StreamingUiState.Session -> state.copy(greenWords = state.greenWords + added)
                else -> state
            }
        }
    }

    private suspend fun stopSession() {
        sessionToken++
        countdownJob?.cancel()
        countdownJob = null
        tailJob?.cancel()
        tailJob = null
        autoNextJob?.cancel()
        autoNextJob = null
        val currentEngine = engine
        engine = null
        val currentAsr = asr
        asr = null
        matcher = null
        withContext(Dispatchers.IO) {
            currentEngine?.stop()
            currentAsr?.close()
        }
    }

    private suspend fun ensurePcm(segment: ShadowingSegment): ShortArray? {
        val path = audioPathFor(segment) ?: return null
        val cached = pcmCache
        if (cached != null && pcmCachePath == path) return cached
        val pcm = try {
            AudioPcmDecoder.decodeFile(path)
        } catch (e: Exception) {
            Log.w(TAG, "decode failed path=$path", e)
            return null
        }
        pcmCache = pcm
        pcmCachePath = path
        return pcm
    }

    private suspend fun audioPathFor(segment: ShadowingSegment): String? = when (val audio = segment.audio) {
        is MediaSource.LocalFile -> audio.path
        is MediaSource.Remote -> {
            val target = CacheFiles.audioFile(app.filesDir, audio.url)
            if (target.isFile && target.length() > 0L) {
                target.path
            } else if (binaryFetcher.download(audio.url, target)) {
                target.path
            } else {
                null
            }
        }
        is MediaSource.Asset -> null
    }

    private fun sessionState(
        greenWords: Set<Int>,
        phase: Phase,
        errorRes: Int?,
        countdownSeconds: Int = 0,
    ): StreamingUiState.Session {
        val segment = segments.getOrNull(currentIndex) ?: return StreamingUiState.Session(
            index = currentIndex,
            total = segments.size,
            text = "",
            greenWords = greenWords,
            phase = phase,
            errorRes = errorRes,
            countdownSeconds = countdownSeconds,
        )
        return StreamingUiState.Session(
            index = currentIndex,
            total = segments.size,
            text = segment.text,
            greenWords = greenWords,
            phase = phase,
            errorRes = errorRes,
            countdownSeconds = countdownSeconds,
        )
    }

    private fun updateSession(transform: (StreamingUiState.Session) -> StreamingUiState.Session) {
        mutableState.update { state ->
            if (state is StreamingUiState.Session) transform(state) else state
        }
    }

    class Factory(
        private val application: Application,
        private val itemId: String,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(StreamingShadowingViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return StreamingShadowingViewModel(application, itemId) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    private companion object {
        const val TAG = "StreamingShadow"
        const val COUNTDOWN_SECONDS = StreamingCountdownPolicy.START_SECONDS
        const val AUTO_NEXT_SECONDS = StreamingCountdownPolicy.AUTO_NEXT_SECONDS
    }
}
