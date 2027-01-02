package com.english.app.ui.shadowing

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.english.app.R
import com.english.app.domain.model.ShadowingSource
import com.english.app.domain.shadowing.ShadowingResult
import com.english.app.domain.shadowing.ShadowingScoredSegment
import com.english.app.ui.common.ConfettiView
import com.english.app.ui.common.UpNavigableActivity
import com.english.app.ui.home.HomeActivity
import com.english.app.ui.shadowing.streaming.StreamingShadowingActivity
import com.google.android.material.button.MaterialButton
import kotlin.math.roundToInt

/** 跟读完成页：只展示当次会话结果，返回与「回到首页」都会清理中间页面。 */
class ShadowingResultActivity : UpNavigableActivity() {

    private lateinit var source: ShadowingSource
    private lateinit var result: ShadowingResult
    private lateinit var scoreBlock: View
    private lateinit var scoreText: TextView
    private lateinit var coverageText: TextView
    private lateinit var noScoreText: TextView
    private lateinit var bestWorstBlock: View
    private lateinit var highestLabel: TextView
    private lateinit var highestText: TextView
    private lateinit var lowestLabel: TextView
    private lateinit var lowestText: TextView
    private var resultConfetti: ConfettiView? = null
    private var animationStarted = false
    private var navigating = false
    private var completionTitleRes = 0
    private var streamingMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val parsedSource = parseSource()
        val parsedResult = parseResult()
        if (parsedSource == null || parsedResult == null) {
            finish()
            return
        }
        source = parsedSource
        result = parsedResult
        streamingMode = intent.getBooleanExtra(EXTRA_STREAMING, false)
        setContentView(R.layout.activity_shadowing_result)
        completionTitleRes = savedInstanceState?.getInt(KEY_COMPLETION_TITLE, 0)?.takeIf { it != 0 }
            ?: ShadowingCompletionMessages.pick()
        findViewById<TextView>(R.id.completionTitle).text = getString(completionTitleRes)
        scoreBlock = findViewById(R.id.scoreBlock)
        scoreText = findViewById(R.id.scoreText)
        coverageText = findViewById(R.id.coverageText)
        noScoreText = findViewById(R.id.noScoreText)
        bestWorstBlock = findViewById(R.id.bestWorstBlock)
        highestLabel = findViewById(R.id.highestLabel)
        highestText = findViewById(R.id.highestText)
        lowestLabel = findViewById(R.id.lowestLabel)
        lowestText = findViewById(R.id.lowestText)
        val confetti = findViewById<ConfettiView>(R.id.resultConfetti)
        resultConfetti = confetti
        if (savedInstanceState?.getBoolean(KEY_ANIMATION_STARTED) != true) {
            confetti.post {
                if (isFinishing) return@post
                animationStarted = true
                confetti.play(RESULT_ANIMATION_MS)
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goHome()
            }
        })
        findViewById<MaterialButton>(R.id.retryButton).setOnClickListener { retry() }
        findViewById<MaterialButton>(R.id.homeButton).setOnClickListener { goHome() }
        // 视觉高度 40dp，外层 48dp 容器承担触控高度，条带点击转发到同一动作。
        findViewById<View>(R.id.retryButtonTouch).setOnClickListener { retry() }
        findViewById<View>(R.id.homeButtonTouch).setOnClickListener { goHome() }
        val actionsBar = findViewById<View>(R.id.resultActionsBar)
        ViewCompat.setOnApplyWindowInsetsListener(actionsBar) { view, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            view.updatePadding(top = dp(8), bottom = dp(8) + bottom)
            insets
        }
        render(result)
        if (streamingMode) {
            scoreBlock.isVisible = false
            noScoreText.isVisible = false
            bestWorstBlock.isVisible = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_ANIMATION_STARTED, animationStarted)
        outState.putInt(KEY_COMPLETION_TITLE, completionTitleRes)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        super.onStop()
        resultConfetti?.cancel()
    }

    private fun render(result: ShadowingResult) {
        val overall = result.overallScore
        scoreBlock.isVisible = overall != null
        noScoreText.isVisible = overall == null
        if (overall != null) {
            scoreText.text = getString(R.string.shadowing_result_score_format, overall)
            coverageText.isVisible = result.scoredSegments < result.totalSegments
            if (coverageText.isVisible) {
                coverageText.text = getString(
                    R.string.shadowing_result_coverage_format,
                    result.scoredSegments,
                    result.totalSegments,
                )
            }
        }
        val highest = result.highest
        val lowest = result.lowest
        bestWorstBlock.isVisible = highest != null && lowest != null
        if (highest != null) {
            highestLabel.text = getString(
                R.string.shadowing_result_high_format,
                highest.score,
            )
            highestText.text = highest.text
        }
        if (lowest != null) {
            lowestLabel.text = getString(
                R.string.shadowing_result_low_format,
                lowest.score,
            )
            lowestText.text = lowest.text
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun retry() {
        if (navigating) return
        navigating = true
        if (streamingMode) {
            val remote = source as? ShadowingSource.RemoteItem
            if (remote == null) {
                navigating = false
                return
            }
            startActivity(StreamingShadowingActivity.newIntent(this, remote.itemId))
            finish()
            return
        }
        val intent = when (val current = source) {
            is ShadowingSource.AssetLesson -> ShadowingActivity.newIntent(this, current.lessonId)
            is ShadowingSource.RemoteItem ->
                ShadowingActivity.newIntentForRemoteResume(this, current.itemId)
        }
        startActivity(intent)
        finish()
    }

    private fun goHome() {
        if (navigating) return
        navigating = true
        startActivity(
            Intent(this, HomeActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
            ),
        )
        finish()
    }

    private fun parseSource(): ShadowingSource? {
        val id = intent.getStringExtra(EXTRA_SOURCE_ID)?.takeIf { it.isNotBlank() } ?: return null
        return when (intent.getStringExtra(EXTRA_SOURCE_KIND)) {
            SOURCE_KIND_ASSET -> ShadowingSource.AssetLesson(id)
            SOURCE_KIND_REMOTE -> ShadowingSource.RemoteItem(id)
            else -> null
        }
    }

    private fun parseResult(): ShadowingResult? {
        val totalSegments = intent.getIntExtra(EXTRA_TOTAL_SEGMENTS, 0)
        if (totalSegments <= 0) return null
        return ShadowingResult(
            overallScore = if (intent.hasExtra(EXTRA_OVERALL_SCORE)) {
                intent.getIntExtra(EXTRA_OVERALL_SCORE, 0)
            } else {
                null
            },
            totalSegments = totalSegments,
            scoredSegments = intent.getIntExtra(EXTRA_SCORED_SEGMENTS, 0),
            highest = parseSegment(
                EXTRA_HIGHEST_INDEX,
                EXTRA_HIGHEST_TEXT,
                EXTRA_HIGHEST_SCORE,
            ),
            lowest = parseSegment(
                EXTRA_LOWEST_INDEX,
                EXTRA_LOWEST_TEXT,
                EXTRA_LOWEST_SCORE,
            ),
        )
    }

    private fun parseSegment(indexKey: String, textKey: String, scoreKey: String): ShadowingScoredSegment? {
        if (!intent.hasExtra(indexKey)) return null
        val text = intent.getStringExtra(textKey) ?: return null
        return ShadowingScoredSegment(
            index = intent.getIntExtra(indexKey, -1),
            text = text,
            score = intent.getIntExtra(scoreKey, -1),
        )
    }

    companion object {
        private const val RESULT_ANIMATION_MS = 2_000L
        private const val KEY_ANIMATION_STARTED = "animation_started"
        private const val KEY_COMPLETION_TITLE = "completion_title"
        private const val EXTRA_STREAMING = "extra_streaming"
        private const val EXTRA_SOURCE_KIND = "extra_source_kind"
        private const val EXTRA_SOURCE_ID = "extra_source_id"
        private const val EXTRA_TOTAL_SEGMENTS = "extra_total_segments"
        private const val EXTRA_SCORED_SEGMENTS = "extra_scored_segments"
        private const val EXTRA_OVERALL_SCORE = "extra_overall_score"
        private const val EXTRA_HIGHEST_INDEX = "extra_highest_index"
        private const val EXTRA_HIGHEST_TEXT = "extra_highest_text"
        private const val EXTRA_HIGHEST_SCORE = "extra_highest_score"
        private const val EXTRA_LOWEST_INDEX = "extra_lowest_index"
        private const val EXTRA_LOWEST_TEXT = "extra_lowest_text"
        private const val EXTRA_LOWEST_SCORE = "extra_lowest_score"
        private const val SOURCE_KIND_ASSET = "asset"
        private const val SOURCE_KIND_REMOTE = "remote"

        fun newStreamingIntent(
            context: Context,
            itemId: String,
            totalSegments: Int,
        ): Intent = Intent(context, ShadowingResultActivity::class.java)
            .putExtra(EXTRA_STREAMING, true)
            .putExtra(EXTRA_SOURCE_KIND, SOURCE_KIND_REMOTE)
            .putExtra(EXTRA_SOURCE_ID, itemId)
            .putExtra(EXTRA_TOTAL_SEGMENTS, totalSegments)

        fun newIntent(
            context: Context,
            source: ShadowingSource,
            result: ShadowingResult,
        ): Intent {
            val intent = Intent(context, ShadowingResultActivity::class.java)
                .putExtra(
                    EXTRA_SOURCE_KIND,
                    when (source) {
                        is ShadowingSource.AssetLesson -> SOURCE_KIND_ASSET
                        is ShadowingSource.RemoteItem -> SOURCE_KIND_REMOTE
                    },
                )
                .putExtra(
                    EXTRA_SOURCE_ID,
                    when (source) {
                        is ShadowingSource.AssetLesson -> source.lessonId
                        is ShadowingSource.RemoteItem -> source.itemId
                    },
                )
                .putExtra(EXTRA_TOTAL_SEGMENTS, result.totalSegments)
                .putExtra(EXTRA_SCORED_SEGMENTS, result.scoredSegments)
            result.overallScore?.let { intent.putExtra(EXTRA_OVERALL_SCORE, it) }
            putSegment(
                intent,
                result.highest,
                EXTRA_HIGHEST_INDEX,
                EXTRA_HIGHEST_TEXT,
                EXTRA_HIGHEST_SCORE,
            )
            putSegment(
                intent,
                result.lowest,
                EXTRA_LOWEST_INDEX,
                EXTRA_LOWEST_TEXT,
                EXTRA_LOWEST_SCORE,
            )
            return intent
        }

        private fun putSegment(
            intent: Intent,
            segment: ShadowingScoredSegment?,
            indexKey: String,
            textKey: String,
            scoreKey: String,
        ) {
            if (segment == null) return
            intent.putExtra(indexKey, segment.index)
                .putExtra(textKey, segment.text)
                .putExtra(scoreKey, segment.score)
        }
    }
}
