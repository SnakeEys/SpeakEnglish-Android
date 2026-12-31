package com.english.app.ui.detail

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.english.app.R
import com.english.app.data.library.ArticleEmptyReason
import com.english.app.data.library.ArticleLoadResult
import com.english.app.data.library.ArticleRepository
import com.english.app.data.library.CacheOutcome
import com.english.app.data.player.AudioPlayer
import com.english.app.data.player.AudioPlayerProvider
import com.english.app.data.player.PlaybackStatus
import com.english.app.data.player.PlayerError
import com.english.app.data.progress.articleProgressRepository
import com.english.app.data.settings.FollowEntryMode
import com.english.app.data.settings.PronSettings
import com.english.app.data.shadowing.LrcLine
import com.english.app.domain.detail.LrcHighlighter
import com.english.app.domain.library.LibraryTitle
import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ShadowingState
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.shadowing.ShadowingActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ArticleDetailUiState {
    data object Loading : ArticleDetailUiState
    data class Error(val messageRes: Int) : ArticleDetailUiState
    data class Empty(val messageRes: Int) : ArticleDetailUiState

    data class Content(
        val title: String,
        val subtitle: String,
        val lines: List<String>,
        val highlightedIndex: Int,
        val isPlaying: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val followable: Boolean,
        val shadowingState: ShadowingState,
        val cacheState: CacheUiState = CacheUiState.NONE,
    ) : ArticleDetailUiState
}

enum class CacheUiState { NONE, CACHING, CACHED }

class ArticleDetailViewModel(
    application: Application,
    private val item: LibraryItem,
) : AndroidViewModel(application) {

    private val repository = ArticleRepository(application.filesDir)
    private val progressRepository = articleProgressRepository(application)
    private val player: AudioPlayer = AudioPlayerProvider.get(application)
    private val throttle = OperationThrottle()
    private val pronSettings = PronSettings.create(application)

    private val mutableState = MutableStateFlow<ArticleDetailUiState>(ArticleDetailUiState.Loading)
    val state: StateFlow<ArticleDetailUiState> = mutableState.asStateFlow()

    private val mutableEvents = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val events: SharedFlow<Int> = mutableEvents.asSharedFlow()

    private var lrcLines: List<LrcLine> = emptyList()
    private var loadJob: Job? = null
    private var sampleJob: Job? = null
    private var lastSampledPosition = -1L
    private var autoPlayPending = false
    private var audioSource: MediaSource? = null
    private var restorePending = false
    private var handedOff = false
    private var pendingResumeMs: Long? = null
    private var resumeOnRestore = false

    init {
        viewModelScope.launch {
            player.state.collect(::onPlaybackState)
        }
    }

    fun load() {
        if (loadJob?.isActive == true) return
        if (mutableState.value is ArticleDetailUiState.Content) return
        mutableState.value = ArticleDetailUiState.Loading
        loadJob = viewModelScope.launch {
            when (val result = repository.load(item)) {
                is ArticleLoadResult.Content -> {
                    lrcLines = result.lrcLines
                    lastSampledPosition = -1L
                    mutableState.value = ArticleDetailUiState.Content(
                        title = LibraryTitle.displayTitle(item.title),
                        subtitle = item.category,
                        lines = result.lines,
                        highlightedIndex = -1,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = 0L,
                        followable = lrcLines.isNotEmpty(),
                        shadowingState = withContext(Dispatchers.IO) {
                            ShadowingState.of(progressRepository.get(item.id))
                        },
                        cacheState = if (repository.isFullyCached(item)) {
                            CacheUiState.CACHED
                        } else {
                            CacheUiState.NONE
                        },
                    )
                    audioSource = result.audio
                    player.prepare(result.audio)
                    autoPlayPending = true
                    player.play()
                }
                is ArticleLoadResult.Empty -> {
                    mutableState.value = ArticleDetailUiState.Empty(
                        when (result.reason) {
                            ArticleEmptyReason.OFFLINE_NO_CACHE -> R.string.detail_empty_offline
                            ArticleEmptyReason.NO_CONTENT -> R.string.detail_body_empty
                        },
                    )
                }
            }
        }
    }

    fun togglePlayback() {
        if (!throttle.tryAcquire("fab_toggle")) return
        val content = mutableState.value as? ArticleDetailUiState.Content ?: return
        if (content.isPlaying) {
            player.pause()
        } else if (player.state.value.status == PlaybackStatus.PREPARING) {
            autoPlayPending = true
        } else {
            player.play()
        }
    }

    fun onSeekRequested(positionMs: Long) {
        if (!throttle.tryAcquire("seek")) return
        player.seekTo(positionMs)
        lastSampledPosition = positionMs
        updateContent {
            it.copy(
                positionMs = positionMs,
                highlightedIndex = LrcHighlighter.currentLineIndex(lrcLines, positionMs),
            )
        }
    }

    /** 点击正文段落：跳到该 LRC 行起始时间，播放/暂停状态不变。 */
    fun onLineTapped(index: Int) {
        if (index !in lrcLines.indices) return
        if (!throttle.tryAcquire("line_tap")) return
        val startMs = lrcLines[index].startMs
        player.seekTo(startMs)
        lastSampledPosition = startMs
        updateContent {
            it.copy(
                positionMs = startMs,
                highlightedIndex = LrcHighlighter.currentLineIndex(lrcLines, startMs),
            )
        }
    }

    fun onScreenStopped() {
        // 已把播放器交给跟读页时不再暂停，否则会打断跟读页的播放。
        if (handedOff) return
        player.pause()
    }

    fun onScreenStarted() {
        if (!restorePending) return
        restorePending = false
        handedOff = false
        val source = audioSource ?: return
        if (pendingResumeMs == null) return
        autoPlayPending = resumeOnRestore
        player.prepare(source)
    }

    fun refreshShadowingState() {
        if (mutableState.value !is ArticleDetailUiState.Content) return
        viewModelScope.launch {
            val state = withContext(Dispatchers.IO) {
                ShadowingState.of(progressRepository.get(item.id))
            }
            updateContent { it.copy(shadowingState = state) }
        }
    }

    fun cacheArticle() {
        if (!throttle.tryAcquire("cache")) return
        val current = mutableState.value as? ArticleDetailUiState.Content ?: return
        if (current.cacheState == CacheUiState.CACHING) return
        updateContent { it.copy(cacheState = CacheUiState.CACHING) }
        viewModelScope.launch {
            when (repository.cache(item)) {
                CacheOutcome.Success -> {
                    updateContent { it.copy(cacheState = CacheUiState.CACHED) }
                    mutableEvents.tryEmit(R.string.detail_cache_done)
                }
                is CacheOutcome.Failure -> {
                    updateContent { it.copy(cacheState = CacheUiState.NONE) }
                    mutableEvents.tryEmit(R.string.detail_cache_failed)
                }
            }
        }
    }

    val followEntryMode: FollowEntryMode
        get() = pronSettings.followEntryMode

    fun rememberFollowEntryMode(mode: FollowEntryMode) {
        pronSettings.setFollowEntryMode(mode)
    }

    fun followIntent(): Intent? {
        if (!throttle.tryAcquire("fab_follow")) return null
        if (lrcLines.isEmpty()) return null
        restorePending = true
        handedOff = true
        val content = mutableState.value as? ArticleDetailUiState.Content
        pendingResumeMs = content?.positionMs
        resumeOnRestore = content?.isPlaying == true
        return ShadowingActivity.newIntentForRemote(getApplication(), item.id, handoffToDetail = true)
    }

    override fun onCleared() {
        sampleJob?.cancel()
        player.pause()
    }

    private fun onPlaybackState(state: com.english.app.data.player.PlaybackState) {
        // 跟读页在此期间借用同一个播放器，其状态与本文进度无关，忽略以免污染进度与播放标记。
        if (handedOff) return
        when (state.status) {
            PlaybackStatus.PLAYING -> {
                updateContent { it.copy(isPlaying = true, durationMs = state.durationMs) }
                startSampling()
            }
            PlaybackStatus.PAUSED, PlaybackStatus.COMPLETED, PlaybackStatus.IDLE -> {
                updateContent { it.copy(isPlaying = false) }
                stopSampling()
            }
            PlaybackStatus.ERROR -> {
                stopSampling()
                mutableState.value = ArticleDetailUiState.Error(
                    when (state.error) {
                        is PlayerError.RemoteFailed -> R.string.playback_error_network
                        else -> R.string.detail_error_data
                    },
                )
            }
            PlaybackStatus.PREPARED -> {
                pendingResumeMs?.let { positionMs ->
                    pendingResumeMs = null
                    player.seekTo(positionMs)
                }
                if (autoPlayPending) {
                    autoPlayPending = false
                    player.play()
                }
            }
            PlaybackStatus.PREPARING -> Unit
        }
    }

    private fun startSampling() {
        if (sampleJob != null) return
        sampleJob = viewModelScope.launch {
            while (isActive) {
                val position = player.currentPositionMs()
                if (position != lastSampledPosition) {
                    lastSampledPosition = position
                    updateContent {
                        it.copy(
                            positionMs = position,
                            highlightedIndex = LrcHighlighter.currentLineIndex(lrcLines, position),
                        )
                    }
                }
                delay(SAMPLE_INTERVAL_MS)
            }
        }
    }

    private fun stopSampling() {
        sampleJob?.cancel()
        sampleJob = null
    }

    private fun updateContent(
        transform: (ArticleDetailUiState.Content) -> ArticleDetailUiState.Content,
    ) {
        val current = mutableState.value as? ArticleDetailUiState.Content ?: return
        mutableState.value = transform(current)
    }

    class Factory(
        private val application: Application,
        private val item: LibraryItem,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ArticleDetailViewModel(application, item) as T
        }
    }

    private companion object {
        const val SAMPLE_INTERVAL_MS = 200L
    }
}
