package com.english.app.ui.shadowing

import android.Manifest
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.AndroidRuntimeException
import android.util.TypedValue
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.data.pronunciation.ModelDownloadState
import com.english.app.data.pronunciation.ModelState
import com.english.app.data.dictionary.DictionaryState
import com.english.app.data.dictionary.LookupOutcome
import com.english.app.data.settings.PronSettings
import com.english.app.domain.model.ShadowingSource
import com.english.app.domain.progress.ShadowingNavigation
import com.english.app.domain.pronunciation.Accent
import com.english.app.domain.pronunciation.AccentScores
import com.english.app.domain.pronunciation.InvalidReason
import com.english.app.domain.pronunciation.NormalizedSentence
import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.SentenceWordHighlighter
import com.english.app.domain.pronunciation.WordScoreView
import com.english.app.domain.pronunciation.WordTokenizer
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.progressindicator.CircularProgressIndicator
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
        val forAutoRecord = permissionRequestedForAutoRecord
        permissionRequestedForAutoRecord = false
        viewModel.onRecordPermissionResult(granted)
        if (granted) {
            if (!forAutoRecord) viewModel.onRecordStart()
        } else {
            viewModel.onPermissionDenied()
        }
    }

    private var permissionRequestedForAutoRecord = false

    private lateinit var contentScroll: View
    private lateinit var actionBar: View
    private lateinit var stateView: StateView
    private lateinit var progressText: TextView
    private lateinit var selectSegmentButton: MaterialButton
    private lateinit var sentenceText: TextView
    private var wordSheet: BottomSheetDialog? = null
    private lateinit var wordSpeaker: com.english.app.data.tts.WordSpeaker
    private lateinit var demoStatusText: TextView
    private lateinit var micHintText: TextView
    private lateinit var replayDemoButton: Button
    private lateinit var recordButton: FloatingActionButton
    private lateinit var recordRing: MicRingView
    private lateinit var replayRecordingButton: Button
    private lateinit var recordingWaveform: RecordingWaveformView
    private lateinit var previousButton: MaterialButton
    private lateinit var nextButton: MaterialButton
    private lateinit var errorText: TextView
    private lateinit var settingsButton: Button
    private lateinit var scorePanel: View
    private lateinit var scoreSentenceText: TextView
    private lateinit var scoreBandText: TextView
    private lateinit var scoreAccentText: TextView
    private lateinit var scoreAdviceText: TextView

    private var modelRing: CircularProgressIndicator? = null
    private var modelActionView: View? = null
    private var shownPrompt: ScoringPrompt? = null
    private var shownFinishPrompt: List<IncompleteSegment>? = null

    private var ringAnimator: ValueAnimator? = null
    private var longPressArmed = false
    private var startedByLongPress = false
    private var handoffToDetail = false
    private var explicitLeave = false
    private var resultLaunched = false
    private var renderedSegmentKey: Int? = null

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
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        contentScroll = findViewById(R.id.contentScroll)
        actionBar = findViewById(R.id.actionBar)
        stateView = findViewById(R.id.stateView)
        progressText = findViewById(R.id.progressText)
        selectSegmentButton = findViewById(R.id.selectSegmentButton)
        sentenceText = findViewById(R.id.sentenceText)
        sentenceText.movementMethod = LinkMovementMethod.getInstance()
        wordSpeaker = com.english.app.data.tts.WordSpeaker(applicationContext) {
            Toast.makeText(this, R.string.word_sheet_speak_failed, Toast.LENGTH_SHORT).show()
        }
        wordSpeaker.init()
        demoStatusText = findViewById(R.id.demoStatusText)
        micHintText = findViewById(R.id.micHintText)
        replayDemoButton = findViewById(R.id.replayDemoButton)
        recordButton = findViewById(R.id.recordButton)
        recordRing = findViewById(R.id.recordRing)
        // FAB 默认按 colorOnSecondary（两套主题均为黑）着色，会盖掉矢量填色；按主题显式指定。
        recordButton.imageTintList =
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.mic_icon))
        replayRecordingButton = findViewById(R.id.replayRecordingButton)
        recordingWaveform = findViewById(R.id.recordingWaveform)
        previousButton = findViewById(R.id.previousButton)
        nextButton = findViewById(R.id.nextButton)
        errorText = findViewById(R.id.errorText)
        settingsButton = findViewById(R.id.settingsButton)
        scorePanel = findViewById(R.id.scorePanel)
        scoreSentenceText = findViewById(R.id.scoreSentenceText)
        scoreBandText = findViewById(R.id.scoreBandText)
        scoreAccentText = findViewById(R.id.scoreAccentText)
        scoreAdviceText = findViewById(R.id.scoreAdviceText)

        // 手势条/导航栏不遮挡底部三键；左右与顶部由布局 padding 负责。
        ViewCompat.setOnApplyWindowInsetsListener(actionBar) { view, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            view.updatePadding(top = dp(12), bottom = dp(12) + bottom)
            insets
        }

        selectSegmentButton.setOnClickListener { showSegmentDialog() }
        replayDemoButton.setOnClickListener { viewModel.onReplayDemo() }
        replayRecordingButton.setOnClickListener { viewModel.onReplayRecording() }
        nextButton.setOnClickListener { viewModel.onNext() }
        previousButton.setOnClickListener { viewModel.onPrevious() }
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
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.completionResult.collect { result ->
                    if (result == null || resultLaunched) return@collect
                    resultLaunched = true
                    viewModel.onCompletionHandled()
                    startActivity(
                        ShadowingResultActivity.newIntent(this@ShadowingActivity, source, result),
                    )
                    finish()
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.amplitude.collect { level ->
                    if (currentStage() == ShadowingStage.RECORDING) recordingWaveform.pushLevel(level)
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.modelState.collect(::renderModelState)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.modelDownloadState.collect { download ->
                    when (download) {
                        is ModelDownloadState.Downloading ->
                            renderModelState(ModelState.Downloading(download.percent))
                        is ModelDownloadState.Completed ->
                            renderModelState(viewModel.modelState.value)
                        else -> Unit
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.prompt.collect { prompt ->
                    if (prompt != null && prompt != shownPrompt) {
                        shownPrompt = prompt
                        showPrompt(prompt)
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.finishPrompt.collect { missing ->
                    if (missing == null) {
                        shownFinishPrompt = null
                        return@collect
                    }
                    if (missing == shownFinishPrompt) return@collect
                    shownFinishPrompt = missing
                    showFinishPrompt(missing)
                }
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_shadowing, menu)
        val actionView = menu.findItem(R.id.actionModelStatus).actionView ?: return true
        modelActionView = actionView
        modelRing = actionView.findViewById(R.id.modelProgressRing)
        // 点击区挂在 48dp 容器上，环本身只有 24dp，直接给环加监听会点不中。
        actionView.setOnClickListener { onModelAction() }
        modelActionView?.contentDescription = getString(R.string.pron_model_action)
        renderModelState(viewModel.modelState.value)
        return true
    }

    override fun onStart() {
        super.onStart()
        explicitLeave = false
        requestAutoRecordPermissionIfNeeded()
    }

    /** 开关开启时进入页面就申请权限；拒绝只提示一次，之后仍可用手动录音。 */
    private fun requestAutoRecordPermissionIfNeeded() {
        if (!viewModel.autoRecordEnabled) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onRecordPermissionResult(true)
            return
        }
        val settings = PronSettings.create(applicationContext)
        if (settings.autoRecordPermissionPrompted) return
        settings.setAutoRecordPermissionPrompted()
        permissionRequestedForAutoRecord = true
        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onStop() {
        super.onStop()
        wordSheet?.dismiss()
        wordSheet = null
        recordButton.removeCallbacks(longPressRunnable)
        applyRecordingAnimation(false)
        when {
            // 旋转/分屏：评分与录音都继续，重建后的 Activity 重新绑定状态。
            isChangingConfigurations -> Unit
            // 仅「跟读页 -> 详情页」的交接场景在退出时不暂停，由详情页 onStart 重新 prepare 并续播。
            isFinishing && handoffToDetail -> Unit
            // 返回/完成/显式跳转：取消评分并复位。
            isFinishing || explicitLeave -> viewModel.onUserLeaving()
            // 切后台：停采集/播放，评分继续，结果可落地。
            else -> viewModel.onScreenStopped()
        }
    }

    override fun onDestroy() {
        wordSpeaker.shutdown()
        super.onDestroy()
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
        explicitLeave = true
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

    private fun showFinishPrompt(missing: List<IncompleteSegment>) {
        val builder = SpannableStringBuilder(
            getString(R.string.shadowing_finish_incomplete_hint),
        ).append("\n\n")
        missing.forEachIndexed { position, item ->
            val start = builder.length
            builder.append(getString(R.string.shadowing_segment_index_format, item.index + 1))
            val end = builder.length
            builder.setSpan(
                StyleSpan(Typeface.BOLD),
                start,
                end,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            builder.setSpan(
                ForegroundColorSpan(
                    ContextCompat.getColor(this, R.color.answer_wrong),
                ),
                start,
                end,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            builder.append("\n").append(item.text)
            if (position != missing.lastIndex) builder.append("\n\n")
        }
        val dialogView = layoutInflater.inflate(R.layout.dialog_incomplete_segments, null)
        dialogView.findViewById<TextView>(R.id.incompleteSegmentsText).text = builder

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.shadowing_finish_incomplete_title)
            .setView(dialogView)
            .setPositiveButton(R.string.shadowing_finish_incomplete_confirm) { _, _ ->
                viewModel.confirmFinish()
            }
            .setNegativeButton(R.string.shadowing_finish_incomplete_cancel) { _, _ ->
                viewModel.dismissFinishPrompt()
            }
            .setOnCancelListener { viewModel.dismissFinishPrompt() }
            .show()
    }

    private fun showSegmentDialog() {
        val state = viewModel.state.value as? ShadowingUiState.Segment ?: return
        var selected = state.index
        val dialogView = layoutInflater.inflate(R.layout.dialog_segment_select, null)
        val list = dialogView.findViewById<RecyclerView>(R.id.segmentSelectList)
        val layoutManager = LinearLayoutManager(this)
        val adapter = SegmentSelectAdapter { selected = it }
        list.layoutManager = layoutManager
        list.adapter = adapter
        adapter.submit(state.segments, state.index)
        layoutManager.scrollToPositionWithOffset(state.index, 0)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.shadowing_segment_dialog_title)
            .setView(dialogView)
            .setPositiveButton(R.string.shadowing_segment_dialog_confirm) { _, _ ->
                viewModel.onSegmentSelected(selected)
            }
            .setNegativeButton(R.string.shadowing_segment_dialog_cancel, null)
            .create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setCancelable(false)
        dialog.show()
    }

    private fun startRecordingWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onRecordStart()
        } else {
            permissionRequestedForAutoRecord = false
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun currentStage(): ShadowingStage? {
        return (viewModel.state.value as? ShadowingUiState.Segment)?.stage
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()

    /** 录音状态的视觉反馈：唯一入口，避免点击/长按两条路径各写一份。 */
    private fun applyRecordingAnimation(active: Boolean) {
        if (active) {
            if (ringAnimator?.isRunning == true) return
            recordRing.visibility = View.VISIBLE
            ringAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = RING_ROTATION_MS
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener { recordRing.startAngle = it.animatedValue as Float }
            }.also { it.start() }
        } else {
            ringAnimator?.cancel()
            ringAnimator = null
            recordRing.visibility = View.INVISIBLE
            recordRing.startAngle = 0f
        }
    }

    private fun render(state: ShadowingUiState) {
        applyRecordingAnimation(state is ShadowingUiState.Segment && state.stage == ShadowingStage.RECORDING)
        val recording = state is ShadowingUiState.Segment && state.stage == ShadowingStage.RECORDING
        recordingWaveform.isVisible = recording
        if (!recording) recordingWaveform.reset()
        when (state) {
            ShadowingUiState.Loading -> {
                contentScroll.isVisible = false
                actionBar.isVisible = false
                stateView.showLoading()
            }
            is ShadowingUiState.LoadError -> {
                contentScroll.isVisible = false
                actionBar.isVisible = false
                stateView.showError(getString(state.messageRes)) {
                    viewModel.reload()
                }
            }
            ShadowingUiState.Empty -> {
                contentScroll.isVisible = false
                actionBar.isVisible = false
                stateView.showEmpty(getString(R.string.shadowing_lesson_list_empty))
            }
            ShadowingUiState.OfflineNoCache -> {
                contentScroll.isVisible = false
                actionBar.isVisible = false
                stateView.showEmpty(getString(R.string.shadowing_error_offline_no_cache))
            }
            is ShadowingUiState.Segment -> {
                stateView.hide()
                contentScroll.isVisible = true
                actionBar.isVisible = true
                renderSegment(state)
            }
        }
    }

    private fun renderSegment(state: ShadowingUiState.Segment) {
        stateView.hide()
        contentScroll.visibility = View.VISIBLE

        progressText.visibility = View.VISIBLE
        progressText.text = getString(
            R.string.shadowing_progress_format,
            state.index + 1,
            state.total,
        )
        selectSegmentButton.isEnabled = state.stage != ShadowingStage.ALL_DONE

        sentenceText.visibility = View.VISIBLE
        val scored = (state.scoring as? ScoringUi.Scored)?.value
        val segmentKey = state.index
        if (renderedSegmentKey != null && renderedSegmentKey != segmentKey) {
            wordSheet?.dismiss()
            wordSheet = null
        }
        renderedSegmentKey = segmentKey
        sentenceText.text = sentenceSpannable(state.text, scored)

        demoStatusText.visibility = View.VISIBLE
        demoStatusText.text = getString(
            when (state.stage) {
                ShadowingStage.DEMO_PLAYING -> R.string.shadowing_playing_demo
                ShadowingStage.RECORDING -> R.string.shadowing_recording
                ShadowingStage.RECORDED, ShadowingStage.REPLAYING -> R.string.shadowing_recorded
                else -> R.string.shadowing_waiting
            },
        )
        micHintText.text = when {
            state.stage == ShadowingStage.RECORDING ->
                getString(R.string.shadowing_mic_hint_recording)
            state.precheck is ScoringPrecheck.Unavailable ->
                getString(R.string.pron_selfcheck_failed)
            state.precheck is ScoringPrecheck.Failed ->
                getString(invalidReasonRes((state.precheck as ScoringPrecheck.Failed).reason))
            state.precheck is ScoringPrecheck.Checking ->
                getString(R.string.pron_precheck_checking)
            state.precheck is ScoringPrecheck.Ready &&
                (state.precheck as ScoringPrecheck.Ready).skippedWords > 0 ->
                getString(
                    R.string.pron_skipped_words_format,
                    (state.precheck as ScoringPrecheck.Ready).skippedWords,
                )
            else -> getString(R.string.shadowing_mic_hint)
        }

        replayDemoButton.visibility = View.VISIBLE
        replayDemoButton.isEnabled = state.stage == ShadowingStage.AWAITING ||
            state.stage == ShadowingStage.RECORDED

        recordButton.visibility = View.VISIBLE
        recordButton.isEnabled = state.stage == ShadowingStage.AWAITING ||
            state.stage == ShadowingStage.RECORDED ||
            state.stage == ShadowingStage.RECORDING
        recordButton.contentDescription = getString(
            if (state.stage == ShadowingStage.RECORDING) {
                R.string.shadowing_recording_action
            } else {
                R.string.shadowing_record_action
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

        nextButton.text = getString(
            if (state.index == state.total - 1) {
                R.string.shadowing_finish
            } else {
                R.string.shadowing_next_segment
            },
        )
        previousButton.isEnabled = ShadowingNavigation.canGoPrevious(state.index) &&
            state.stage != ShadowingStage.ALL_DONE
        nextButton.isEnabled = if (state.index == state.total - 1) {
            state.stage == ShadowingStage.RECORDED && state.scoring != ScoringUi.Scoring
        } else {
            state.stage != ShadowingStage.ALL_DONE
        }

        errorText.visibility = if (state.errorTextRes != null) View.VISIBLE else View.GONE
        errorText.text = state.errorTextRes?.let { getString(it) }.orEmpty()
        settingsButton.visibility =
            if (state.permissionDenied) View.VISIBLE else View.GONE

        renderScoring(state)
    }

    /** 只显示本次录音产生的分数；进入与换句均为 Idle，全部读完隐藏。 */
    private fun renderScoring(state: ShadowingUiState.Segment) {
        if (state.stage == ShadowingStage.ALL_DONE) {
            scorePanel.isVisible = false
            return
        }
        scorePanel.isVisible = true

        when (val scoring = state.scoring) {
            ScoringUi.Idle -> scorePanel.isVisible = false
            ScoringUi.Scoring -> {
                scoreSentenceText.visibility = View.VISIBLE
                scoreSentenceText.setText(R.string.pron_scoring)
                hideScoreDetails()
            }
            is ScoringUi.Scored -> {
                scoreSentenceText.visibility = View.VISIBLE
                scoreSentenceText.text = getString(
                    R.string.pron_score_format,
                    scoring.value.sentenceScore,
                )
                scoreBandText.visibility = View.VISIBLE
                scoreBandText.setText(bandLabelRes(scoring.value.band))
                scoreAccentText.visibility = View.VISIBLE
                scoreAccentText.text = accentSummary(scoring.value.accents)
                scoreAdviceText.visibility = View.VISIBLE
                scoreAdviceText.text = adviceText(scoring.value, scoring.adviceVariant)
            }
            is ScoringUi.Invalid -> {
                scoreSentenceText.visibility = View.VISIBLE
                scoreSentenceText.setText(invalidReasonRes(scoring.reason))
                hideScoreDetails()
            }
            ScoringUi.Unavailable -> {
                scoreSentenceText.visibility = View.VISIBLE
                scoreSentenceText.setText(R.string.pron_model_not_ready)
                hideScoreDetails()
            }
            ScoringUi.Unsupported -> {
                scoreSentenceText.visibility = View.VISIBLE
                scoreSentenceText.setText(R.string.pron_unsupported_device)
                hideScoreDetails()
            }
        }
    }

    private fun hideScoreDetails() {
        scoreBandText.visibility = View.GONE
        scoreAccentText.visibility = View.GONE
        scoreAdviceText.visibility = View.GONE
    }

    private fun accentSummary(accents: AccentScores): String {
        val missing = getString(R.string.pron_accent_missing)
        return getString(
            R.string.pron_accent_scores_format,
            accents.enGb?.toString() ?: missing,
            accents.enUs?.toString() ?: missing,
            getString(ScoreUiFormat.accentLabelRes(accents.used)),
        )
    }

    private fun invalidReasonRes(reason: InvalidReason): Int = when (reason) {
        InvalidReason.TOO_SHORT -> R.string.pron_invalid_too_short
        InvalidReason.UNSUPPORTED_TEXT -> R.string.pron_invalid_unsupported_text
        InvalidReason.G2P_FAILED -> R.string.pron_invalid_g2p_failed
        InvalidReason.ALIGN_FAILED -> R.string.pron_invalid_align_failed
        InvalidReason.UNKNOWN -> R.string.pron_invalid_unknown
    }

    private fun adviceText(value: NormalizedSentence, variant: Int): String {
        val advice = getString(adviceRes(value.band, variant))
        val details = ArrayList<String>(3)
        details += advice
        val skipped = value.skippedWords
        if (skipped > 0) {
            details += getString(R.string.pron_skipped_words_format, skipped)
        } else {
            value.focusWord?.let { focus ->
                details += getString(R.string.pron_advice_focus_format, focus.word)
            }
        }
        details += getString(R.string.pron_score_explain)
        return details.joinToString("\n")
    }

    /** 在原句文本上按词级档位着色；词级 span 全部可点击打开单词详情。 */
    private fun sentenceSpannable(text: String, scored: NormalizedSentence?): CharSequence {
        val words = scored?.words.orEmpty()
        val highlights = SentenceWordHighlighter.highlights(text, words)
        val tokens = WordTokenizer.tokenize(text)
        if (highlights.isEmpty() && tokens.isEmpty()) return text
        val builder = SpannableStringBuilder(text)
        val accent = scored?.accents?.used ?: Accent.EnUs
        for (highlight in highlights) {
            builder.setSpan(
                ForegroundColorSpan(ContextCompat.getColor(this, bandColorRes(highlight.band))),
                highlight.start,
                highlight.end,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        for (token in tokens) {
            if (!token.isWordLike) continue
            val word = words.firstOrNull { it.spanStart == token.spanStart }
            builder.setSpan(
                object : ClickableSpan() {
                    override fun onClick(widget: View) {
                        showWordDetail(token.word, word, accent)
                    }

                    override fun updateDrawState(ds: TextPaint) {
                        ds.isUnderlineText = false
                    }
                },
                token.spanStart,
                token.spanEnd,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        return builder
    }

    private fun showWordDetail(word: String, scored: WordScoreView?, accent: Accent) {
        wordSheet?.dismiss()
        val formsGb = viewModel.wordIpaForms(word, Accent.EnGb)
        val formsUs = viewModel.wordIpaForms(word, Accent.EnUs)
        val ipaGb = ipaDisplay(formsGb?.strong.orEmpty().joinToString(""))
        val ipaUs = ipaDisplay(formsUs?.strong.orEmpty().joinToString(""))
        // 弱读与口音无关（WeakForms 单表），取任一口音结果。
        val ipaWeak = formsGb?.weak?.joinToString("")?.let { ipaDisplay(it) }
        lifecycleScope.launch {
            val outcome = viewModel.lookupMeaning(word)
            val state = viewModel.dictionaryState.value
            val meaning = (outcome as? LookupOutcome.Found)?.meaning.orEmpty()
            val actionLabel = when (outcome) {
                is LookupOutcome.NotReady -> dictionaryActionLabel(state)
                else -> null
            }
            val actionEnabled = state !is DictionaryState.Downloading &&
                state !is DictionaryState.Installing
            val content = WordDetailSheet.Content(
                word = word,
                score = scored,
                ipaGb = ipaGb,
                ipaUs = ipaUs,
                ipaWeak = ipaWeak,
                meaning = meaning,
                saved = viewModel.isWordSaved(word),
                adoptedAccent = accent,
                speakEnabledGb = wordSpeaker.isLanguageAvailable(Accent.EnGb) ||
                    ipaGb.isNotBlank(),
                speakEnabledUs = wordSpeaker.isLanguageAvailable(Accent.EnUs) ||
                    ipaUs.isNotBlank(),
                meaningActionLabel = actionLabel,
                meaningActionEnabled = actionEnabled,
            )
            wordSheet = WordDetailSheet.show(
                context = this@ShadowingActivity,
                content = content,
                onSpeak = { target -> wordSpeaker.speak(word, target) },
                onToggleFavorite = { viewModel.toggleSavedWord(word) },
                onMeaningAction = { viewModel.ensureDictionaryReady() },
            )
        }
    }

    private fun dictionaryActionLabel(state: DictionaryState): String = when (state) {
        is DictionaryState.Downloading ->
            getString(R.string.word_sheet_dictionary_downloading, state.percent)
        DictionaryState.Installing -> getString(R.string.word_sheet_dictionary_installing)
        is DictionaryState.Failed -> getString(R.string.word_sheet_dictionary_retry)
        else -> getString(R.string.word_sheet_download_dictionary)
    }

    private fun ipaDisplay(raw: String): String = if (raw.isBlank()) "" else "/$raw/"

    @StringRes
    private fun bandLabelRes(band: ScoreBand): Int = ScoreUiFormat.bandLabelRes(band)

    @StringRes
    private fun adviceRes(band: ScoreBand, variant: Int): Int = when (band) {
        ScoreBand.EXCELLENT -> variantRes(
            variant,
            R.string.pron_advice_excellent_1,
            R.string.pron_advice_excellent_2,
            R.string.pron_advice_excellent_3,
        )
        ScoreBand.GOOD -> variantRes(
            variant,
            R.string.pron_advice_good_1,
            R.string.pron_advice_good_2,
            R.string.pron_advice_good_3,
        )
        ScoreBand.FAIR -> variantRes(
            variant,
            R.string.pron_advice_fair_1,
            R.string.pron_advice_fair_2,
            R.string.pron_advice_fair_3,
        )
        ScoreBand.WEAK -> variantRes(
            variant,
            R.string.pron_advice_weak_1,
            R.string.pron_advice_weak_2,
            R.string.pron_advice_weak_3,
        )
        ScoreBand.POOR -> variantRes(
            variant,
            R.string.pron_advice_poor_1,
            R.string.pron_advice_poor_2,
            R.string.pron_advice_poor_3,
        )
    }

    @StringRes
    private fun variantRes(variant: Int, first: Int, second: Int, third: Int): Int = when (variant) {
        2 -> second
        3 -> third
        else -> first
    }

    @ColorRes
    private fun bandColorRes(band: ScoreBand): Int = ScoreUiFormat.bandColorRes(band)

    /** 右上角环：就绪=满环不可点，首拷=不定态，其余=空环可点（弹下载确认）。 */
    private fun renderModelState(state: ModelState) {
        val ring = modelRing ?: return
        val description: CharSequence = when (state) {
            ModelState.Copying -> getString(R.string.pron_model_preparing)
            is ModelState.Ready -> getString(R.string.pron_model_ready)
            ModelState.Unsupported -> getString(R.string.pron_model_unsupported)
            is ModelState.Downloading ->
                getString(R.string.pron_model_downloading_format, state.percent)
            else -> getString(R.string.pron_model_action)
        }
        modelActionView?.contentDescription = description
        when (state) {
            ModelState.Copying -> {
                ring.isIndeterminate = true
                modelActionView?.isClickable = true
            }
            is ModelState.Ready -> {
                ring.isIndeterminate = false
                ring.setProgressCompat(100, false)
                modelActionView?.isClickable = false
            }
            is ModelState.Downloading -> {
                ring.isIndeterminate = false
                ring.setProgressCompat(state.percent, true)
                modelActionView?.isClickable = true
            }
            else -> {
                ring.isIndeterminate = false
                ring.setProgressCompat(0, false)
                modelActionView?.isClickable = true
            }
        }
    }

    private fun onModelAction() {
        when (viewModel.modelState.value) {
            ModelState.Copying ->
                Toast.makeText(this, R.string.pron_model_preparing, Toast.LENGTH_SHORT).show()
            is ModelState.Ready -> Unit
            is ModelState.Failed -> {
                Toast.makeText(this, R.string.pron_model_failed, Toast.LENGTH_SHORT).show()
                viewModel.prepareModel()
            }
            is ModelState.NotReady ->
                Toast.makeText(this, R.string.pron_model_missing, Toast.LENGTH_SHORT).show()
            is ModelState.Downloading ->
                Toast.makeText(
                    this,
                    getString(R.string.pron_model_downloading_format, viewModel.modelState.value.let {
                        (it as? ModelState.Downloading)?.percent ?: 0
                    }),
                    Toast.LENGTH_SHORT,
                ).show()
            ModelState.Unsupported ->
                Toast.makeText(this, R.string.pron_model_unsupported, Toast.LENGTH_SHORT).show()
            ModelState.NotPrepared -> confirmCopyModels()
        }
    }

    private fun confirmCopyModels() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pron_download_title)
            .setMessage(R.string.pron_download_message)
            .setPositiveButton(R.string.pron_download_confirm) { _, _ ->
                viewModel.prepareModel()
            }
            .setNegativeButton(R.string.pron_cancel, null)
            .show()
    }

    private fun showPrompt(prompt: ScoringPrompt) {
        when (prompt) {
            ScoringPrompt.AskEnable -> MaterialAlertDialogBuilder(this)
                .setTitle(R.string.pron_prompt_title)
                .setMessage(R.string.pron_prompt_message)
                .setPositiveButton(R.string.pron_prompt_enable) { _, _ ->
                    viewModel.onPromptEnable()
                }
                .setNegativeButton(R.string.pron_prompt_skip) { _, _ ->
                    viewModel.onPromptDismiss()
                }
                .setOnCancelListener { viewModel.onPromptDismiss() }
                .show()
            ScoringPrompt.AskDownload -> MaterialAlertDialogBuilder(this)
                .setTitle(R.string.pron_prompt_download_title)
                .setMessage(R.string.pron_prompt_download_message)
                .setPositiveButton(R.string.pron_prompt_download_confirm) { _, _ ->
                    viewModel.onPromptDownload()
                }
                .setNegativeButton(R.string.pron_prompt_download_later) { _, _ ->
                    shownPrompt = null
                }
                .show()
        }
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
        private const val RING_ROTATION_MS = 1200L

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
