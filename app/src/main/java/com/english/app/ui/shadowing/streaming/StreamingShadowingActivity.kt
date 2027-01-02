package com.english.app.ui.shadowing.streaming

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.util.AndroidRuntimeException
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.widget.TextViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.data.asr.VoskModelState
import com.english.app.data.audio.HeadphoneDetector
import com.english.app.data.player.AudioPlayerProvider
import com.english.app.domain.pronunciation.WordTokenizer
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import com.english.app.ui.shadowing.ShadowingResultActivity
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

/** 耳机路径流式影子跟读页：逐词阅读卡片 + 底部流程控制条（独立视觉风格）。 */
class StreamingShadowingActivity : UpNavigableActivity() {

    private val itemId: String by lazy {
        requireNotNull(intent.getStringExtra(EXTRA_ITEM_ID)) { "missing streaming item id" }
    }

    private val viewModel: StreamingShadowingViewModel by lazy {
        ViewModelProvider(
            this,
            StreamingShadowingViewModel.Factory(application, itemId),
        )[StreamingShadowingViewModel::class.java]
    }

    private lateinit var stateView: StateView
    private lateinit var streamingProgress: TextView
    private lateinit var streamingWords: TextView
    private lateinit var streamingStatus: TextView
    private lateinit var streamingError: TextView
    private lateinit var streamingEnd: MaterialButton
    private lateinit var streamingRestart: MaterialButton
    private lateinit var streamingPrevious: MaterialButton
    private lateinit var streamingNext: MaterialButton
    private lateinit var headphoneDetector: HeadphoneDetector
    private var unregisterHeadphone: (() -> Unit)? = null
    private var renderedGreen: Set<Int> = emptySet()
    private var renderedText: String = ""
    private var pieceCompletedLaunched = false
    private var autoPermissionRequested = false
    private var permissionRequestAttempted = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionResult(granted)
        // 拒绝后 VM 状态仍为同一个 NeedPermission 实例，StateFlow 不会重发；手动重渲染以切换重试/前往设置。
        if (!granted) render(viewModel.state.value)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 从详情页进入：暂停详情页共享播放器，避免与影子跟读会话同时占用音频。
        AudioPlayerProvider.get(this).pause()
        pieceCompletedLaunched = savedInstanceState?.getBoolean(KEY_PIECE_LAUNCHED) == true
        autoPermissionRequested = savedInstanceState?.getBoolean(KEY_AUTO_PERMISSION) == true
        permissionRequestAttempted =
            savedInstanceState?.getBoolean(KEY_PERMISSION_REQUESTED) == true
        setContentView(R.layout.activity_streaming_shadowing)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        supportActionBar?.title = getString(R.string.streaming_title)

        headphoneDetector = HeadphoneDetector(getSystemService(Context.AUDIO_SERVICE) as AudioManager)

        stateView = findViewById(R.id.stateView)
        streamingProgress = findViewById(R.id.streamingProgress)
        streamingWords = findViewById(R.id.streamingWords)
        streamingStatus = findViewById(R.id.streamingStatus)
        streamingError = findViewById(R.id.streamingError)
        streamingEnd = findViewById(R.id.streamingEnd)
        streamingRestart = findViewById(R.id.streamingRestart)
        streamingPrevious = findViewById(R.id.streamingPrevious)
        streamingNext = findViewById(R.id.streamingNext)

        streamingEnd.setOnClickListener { viewModel.endSession() }
        streamingRestart.setOnClickListener { viewModel.restart() }
        streamingPrevious.setOnClickListener { viewModel.previous() }
        streamingNext.setOnClickListener { viewModel.next() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        unregisterHeadphone = headphoneDetector.registerHeadphoneLoss { viewModel.onHeadphoneLost() }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.state.value is StreamingUiState.NeedPermission &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.onPermissionResult(true)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_PIECE_LAUNCHED, pieceCompletedLaunched)
        outState.putBoolean(KEY_AUTO_PERMISSION, autoPermissionRequested)
        outState.putBoolean(KEY_PERMISSION_REQUESTED, permissionRequestAttempted)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        unregisterHeadphone?.invoke()
        unregisterHeadphone = null
        super.onStop()
        if (!isChangingConfigurations && !pieceCompletedLaunched) viewModel.onScreenStopped()
    }

    private fun render(state: StreamingUiState) {
        when (state) {
            is StreamingUiState.Loading -> {
                stateView.showLoading()
            }
            is StreamingUiState.LoadError -> {
                stateView.showError(getString(state.messageRes)) { viewModel.reload() }
            }
            is StreamingUiState.NeedHeadphone -> {
                stateView.showError(getString(R.string.streaming_need_headphone)) { viewModel.startSession() }
            }
            is StreamingUiState.NeedPermission -> {
                val message = getString(R.string.shadowing_error_permission)
                if (isPermissionPermanentlyDenied()) {
                    stateView.showError(message, getString(R.string.shadowing_open_settings)) {
                        openAppSettings()
                    }
                } else {
                    stateView.showError(message) {
                        autoPermissionRequested = true
                        permissionRequestAttempted = true
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    if (!autoPermissionRequested) {
                        autoPermissionRequested = true
                        permissionRequestAttempted = true
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
            is StreamingUiState.ModelNotReady -> {
                val model = state.model
                stateView.showError(modelMessage(model)) {
                    // 与精听跟读模型准备失败重试一致：先提示「模型准备失败，正在重试」，再重新触发准备。
                    if (model is VoskModelState.Failed) {
                        Toast.makeText(this, R.string.pron_model_failed, Toast.LENGTH_SHORT).show()
                    }
                    viewModel.downloadModel()
                }
            }
            is StreamingUiState.Session -> {
                stateView.hide()
                renderSession(state)
            }
            StreamingUiState.PieceCompleted -> {
                if (pieceCompletedLaunched) return
                pieceCompletedLaunched = true
                startActivity(
                    ShadowingResultActivity.newStreamingIntent(this, itemId, viewModel.totalSegments),
                )
                finish()
            }
        }
    }

    /** 已申请过且系统不再展示权限框（USER_FIXED/永久拒绝）：重试无效，需要去系统设置开启。 */
    private fun isPermissionPermanentlyDenied(): Boolean =
        permissionRequestAttempted &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED &&
            !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)

    /** 设置页不可用时逐个回退，避免厂商精简设置导致崩溃（与精听跟读一致）。 */
    private fun openAppSettings() {
        val candidates = listOf(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:$packageName".toUri(),
            ),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            if (intent.resolveActivity(packageManager) == null) continue
            try {
                startActivity(intent)
                return
            } catch (e: ActivityNotFoundException) {
                // 尝试下一个候选。
            } catch (e: AndroidRuntimeException) {
                // 厂商壳层拒绝启动该设置页；尝试下一个候选。
            }
        }
    }

    private fun modelMessage(model: VoskModelState): String = when (model) {
        VoskModelState.NotInstalled -> getString(R.string.streaming_model_missing)
        is VoskModelState.Downloading -> getString(R.string.streaming_model_downloading, model.percent)
        VoskModelState.Installing -> getString(R.string.streaming_model_installing)
        is VoskModelState.Failed -> model.message
        VoskModelState.Ready -> getString(R.string.streaming_model_missing)
    }

    private fun renderSession(session: StreamingUiState.Session) {
        streamingProgress.text = getString(R.string.streaming_progress_format, session.index + 1, session.total)
        if (session.text != renderedText || session.greenWords != renderedGreen) {
            renderedText = session.text
            renderedGreen = session.greenWords
            streamingWords.text = wordsSpannable(session.text, session.greenWords)
        }
        streamingStatus.text = if (session.autoNextSeconds > 0) {
            getString(R.string.streaming_phase_auto_next, session.autoNextSeconds)
        } else {
            when (session.phase) {
                Phase.PREPARING -> getString(R.string.streaming_phase_preparing)
                Phase.COUNTDOWN -> getString(R.string.streaming_phase_countdown, session.countdownSeconds)
                Phase.PLAYING -> getString(R.string.streaming_phase_playing)
                Phase.TAIL -> getString(R.string.streaming_phase_tail)
                Phase.ENDED -> getString(R.string.streaming_phase_ended)
            }
        }
        val countdown = session.autoNextSeconds > 0 || session.phase == Phase.COUNTDOWN
        TextViewCompat.setTextAppearance(
            streamingStatus,
            if (countdown) {
                R.style.TextAppearance_SpeakEnglish_StreamingCountdown
            } else {
                R.style.TextAppearance_SpeakEnglish_StreamingStatus
            },
        )
        streamingStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (countdown) R.color.brand_primary else R.color.control_icon_color,
            ),
        )
        if (session.errorRes != null) {
            streamingError.text = getString(session.errorRes)
            streamingError.visibility = android.view.View.VISIBLE
        } else {
            streamingError.visibility = android.view.View.GONE
        }
        streamingPrevious.isEnabled = session.index > 0
        streamingNext.isEnabled = session.index < session.total - 1
    }

    private fun wordsSpannable(text: String, greenWords: Set<Int>): CharSequence {
        if (greenWords.isEmpty()) return text
        val tokens = WordTokenizer.tokenize(text)
        val builder = SpannableStringBuilder(text)
        val color = ContextCompat.getColor(this, R.color.answer_correct)
        for (index in greenWords) {
            val token = tokens.getOrNull(index) ?: continue
            builder.setSpan(
                ForegroundColorSpan(color),
                token.spanStart,
                token.spanEnd,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        return builder
    }

    companion object {
        private const val EXTRA_ITEM_ID = "extra_streaming_item_id"
        private const val KEY_PIECE_LAUNCHED = "piece_completed_launched"
        private const val KEY_AUTO_PERMISSION = "auto_permission_requested"
        private const val KEY_PERMISSION_REQUESTED = "permission_request_attempted"

        fun newIntent(context: Context, itemId: String): Intent =
            Intent(context, StreamingShadowingActivity::class.java).putExtra(EXTRA_ITEM_ID, itemId)
    }
}
