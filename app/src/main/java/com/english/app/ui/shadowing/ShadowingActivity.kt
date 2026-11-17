package com.english.app.ui.shadowing

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.util.AndroidRuntimeException
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.domain.model.ShadowingSource
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import kotlinx.coroutines.launch

class ShadowingActivity : UpNavigableActivity() {

    private lateinit var source: ShadowingSource

    private val viewModel: ShadowingViewModel by lazy {
        ViewModelProvider(
            this,
            ShadowingViewModel.Factory(application, source),
        )[ShadowingViewModel::class.java]
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.onRecordStart()
        } else {
            viewModel.onPermissionDenied()
        }
    }

    private lateinit var contentScroll: View
    private lateinit var stateView: StateView
    private lateinit var progressText: TextView
    private lateinit var sentenceText: TextView
    private lateinit var demoStatusText: TextView
    private lateinit var replayDemoButton: Button
    private lateinit var recordButton: Button
    private lateinit var replayRecordingButton: Button
    private lateinit var nextButton: Button
    private lateinit var errorText: TextView
    private lateinit var retryButton: Button
    private lateinit var settingsButton: Button

    private var longPressArmed = false
    private var startedByLongPress = false
    private var handoffToDetail = false

    private val longPressRunnable = Runnable {
        longPressArmed = true
        val stage = currentStage()
        if (stage == ShadowingStage.AWAITING || stage == ShadowingStage.RECORDED) {
            startedByLongPress = true
            startRecordingWithPermission()
        }
    }

    // 触摸监听用于长按跟读；短按在 ACTION_UP 中显式调用 performClick()。
    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val parsedSource = parseSource()
        if (parsedSource == null) {
            finish()
            return
        }
        source = parsedSource
        handoffToDetail = intent.getBooleanExtra(EXTRA_HANDOFF_TO_DETAIL, false)
        setContentView(R.layout.activity_shadowing)

        contentScroll = findViewById(R.id.contentScroll)
        stateView = findViewById(R.id.stateView)
        progressText = findViewById(R.id.progressText)
        sentenceText = findViewById(R.id.sentenceText)
        demoStatusText = findViewById(R.id.demoStatusText)
        replayDemoButton = findViewById(R.id.replayDemoButton)
        recordButton = findViewById(R.id.recordButton)
        replayRecordingButton = findViewById(R.id.replayRecordingButton)
        nextButton = findViewById(R.id.nextButton)
        errorText = findViewById(R.id.errorText)
        retryButton = findViewById(R.id.retryButton)
        settingsButton = findViewById(R.id.settingsButton)

        replayDemoButton.setOnClickListener { viewModel.onReplayDemo() }
        replayRecordingButton.setOnClickListener { viewModel.onReplayRecording() }
        nextButton.setOnClickListener { viewModel.onNext() }
        retryButton.setOnClickListener { viewModel.onRetry() }
        settingsButton.setOnClickListener { openAppSettings() }
        recordButton.setOnClickListener { onRecordTap() }
        recordButton.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    longPressArmed = false
                    startedByLongPress = false
                    view.postDelayed(longPressRunnable, LONG_PRESS_MS)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    view.removeCallbacks(longPressRunnable)
                    if (longPressArmed) {
                        if (startedByLongPress && currentStage() == ShadowingStage.RECORDING) {
                            viewModel.onRecordStop()
                        }
                    } else {
                        view.performClick()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    view.removeCallbacks(longPressRunnable)
                    if (startedByLongPress && currentStage() == ShadowingStage.RECORDING) {
                        viewModel.onRecordStop()
                    }
                    true
                }
                else -> true
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        recordButton.removeCallbacks(longPressRunnable)
        // 仅「详情页 -> 跟读页」的交接场景在退出时不暂停，由详情页 onStart 重新 prepare 并续播。
        if (!isFinishing || !handoffToDetail) viewModel.onScreenStopped()
    }

    private fun onRecordTap() {
        when (currentStage()) {
            ShadowingStage.AWAITING, ShadowingStage.RECORDED -> startRecordingWithPermission()
            ShadowingStage.RECORDING -> viewModel.onRecordStop()
            else -> Unit
        }
    }

    /** 设置页不可用时逐个回退，避免厂商精简设置导致崩溃。 */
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

    private fun startRecordingWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onRecordStart()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun currentStage(): ShadowingStage? {
        return (viewModel.state.value as? ShadowingUiState.Segment)?.stage
    }

    private fun render(state: ShadowingUiState) {
        when (state) {
            ShadowingUiState.Loading -> {
                contentScroll.isVisible = false
                stateView.showLoading()
            }
            is ShadowingUiState.LoadError -> {
                contentScroll.isVisible = false
                stateView.showError(getString(state.messageRes)) {
                    viewModel.reload()
                }
            }
            ShadowingUiState.Empty -> {
                contentScroll.isVisible = false
                stateView.showEmpty(getString(R.string.shadowing_lesson_list_empty))
            }
            ShadowingUiState.OfflineNoCache -> {
                contentScroll.isVisible = false
                stateView.showEmpty(getString(R.string.shadowing_error_offline_no_cache))
            }
            is ShadowingUiState.Segment -> {
                stateView.hide()
                contentScroll.isVisible = true
                renderSegment(state)
            }
        }
    }

    private fun renderSegment(state: ShadowingUiState.Segment) {
        val allDone = state.stage == ShadowingStage.ALL_DONE
        stateView.hide()
        contentScroll.visibility = View.VISIBLE

        progressText.visibility = View.VISIBLE
        progressText.text = if (allDone) {
            getString(R.string.shadowing_all_done)
        } else {
            getString(R.string.shadowing_progress_format, state.index + 1, state.total)
        }

        sentenceText.visibility = if (allDone) View.GONE else View.VISIBLE
        sentenceText.text = state.text

        demoStatusText.visibility = if (allDone) View.GONE else View.VISIBLE
        demoStatusText.text = getString(
            when (state.stage) {
                ShadowingStage.DEMO_PLAYING -> R.string.shadowing_playing_demo
                ShadowingStage.RECORDED, ShadowingStage.REPLAYING -> R.string.shadowing_recorded
                else -> R.string.shadowing_waiting
            },
        )

        replayDemoButton.visibility = if (allDone) View.GONE else View.VISIBLE
        replayDemoButton.isEnabled = state.stage == ShadowingStage.AWAITING ||
            state.stage == ShadowingStage.RECORDED

        recordButton.visibility = if (allDone) View.GONE else View.VISIBLE
        recordButton.isEnabled = state.stage == ShadowingStage.AWAITING ||
            state.stage == ShadowingStage.RECORDED ||
            state.stage == ShadowingStage.RECORDING
        recordButton.text = getString(
            if (state.stage == ShadowingStage.RECORDING) {
                R.string.shadowing_recording
            } else {
                R.string.shadowing_record
            },
        )

        val showReplayRecording = state.stage == ShadowingStage.RECORDED ||
            state.stage == ShadowingStage.REPLAYING
        replayRecordingButton.visibility =
            if (showReplayRecording) View.VISIBLE else View.GONE
        replayRecordingButton.text = getString(
            if (state.stage == ShadowingStage.REPLAYING) {
                R.string.shadowing_stop_replay
            } else {
                R.string.shadowing_replay_recording
            },
        )

        nextButton.visibility =
            if (state.stage == ShadowingStage.RECORDED) View.VISIBLE else View.GONE
        nextButton.text = getString(
            if (state.index == state.total - 1) {
                R.string.shadowing_finish
            } else {
                R.string.shadowing_next_segment
            },
        )

        errorText.visibility = if (state.errorTextRes != null) View.VISIBLE else View.GONE
        errorText.text = state.errorTextRes?.let { getString(it) }.orEmpty()
        retryButton.visibility =
            if (state.errorTextRes != null && state.retryable) View.VISIBLE else View.GONE
        settingsButton.visibility =
            if (state.permissionDenied) View.VISIBLE else View.GONE
    }

    private fun parseSource(): ShadowingSource? {
        val id = intent.getStringExtra(EXTRA_SOURCE_ID)?.takeIf { it.isNotBlank() } ?: return null
        return when (intent.getStringExtra(EXTRA_SOURCE_KIND)) {
            SOURCE_KIND_ASSET -> ShadowingSource.AssetLesson(id)
            SOURCE_KIND_REMOTE -> ShadowingSource.RemoteItem(id)
            else -> null
        }
    }

    companion object {
        private const val EXTRA_SOURCE_KIND = "extra_source_kind"
        private const val EXTRA_SOURCE_ID = "extra_source_id"
        private const val EXTRA_HANDOFF_TO_DETAIL = "extra_handoff_to_detail"
        private const val SOURCE_KIND_ASSET = "asset"
        private const val SOURCE_KIND_REMOTE = "remote"
        private const val LONG_PRESS_MS = 300L

        fun newIntent(context: Context, lessonId: String): Intent {
            return Intent(context, ShadowingActivity::class.java)
                .putExtra(EXTRA_SOURCE_KIND, SOURCE_KIND_ASSET)
                .putExtra(EXTRA_SOURCE_ID, lessonId)
        }

        fun newIntentForRemote(
            context: Context,
            itemId: String,
            handoffToDetail: Boolean = false,
        ): Intent {
            return Intent(context, ShadowingActivity::class.java)
                .putExtra(EXTRA_SOURCE_KIND, SOURCE_KIND_REMOTE)
                .putExtra(EXTRA_SOURCE_ID, itemId)
                .apply { if (handoffToDetail) putExtra(EXTRA_HANDOFF_TO_DETAIL, true) }
        }

        /** 与 [newIntentForRemote] 同一路径：是否重置只由 DB 的 completed 决定。 */
        fun newIntentForRemoteResume(context: Context, itemId: String): Intent =
            newIntentForRemote(context, itemId)
    }
}
