package com.english.app.ui.detail

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.domain.model.LibraryItem
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch

class ArticleDetailActivity : UpNavigableActivity() {

    private val item: LibraryItem by lazy { requireNotNull(parseItem()) }

    private val viewModel: ArticleDetailViewModel by lazy {
        ViewModelProvider(
            this,
            ArticleDetailViewModel.Factory(application, item),
        )[ArticleDetailViewModel::class.java]
    }

    private lateinit var articleTitle: TextView
    private lateinit var articleSubtitle: TextView
    private lateinit var detailScroll: NestedScrollView
    private lateinit var bodyContainer: LinearLayout
    private lateinit var progressBar: View
    private lateinit var positionSeek: SeekBar
    private lateinit var playButton: FloatingActionButton
    private lateinit var followButton: ExtendedFloatingActionButton
    private lateinit var stateView: StateView

    private val bodyLines = mutableListOf<TextView>()
    private var renderedLines: List<String> = emptyList()
    private var renderedHighlight = -2
    private var userDragging = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (parseItem() == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_article_detail)

        articleTitle = findViewById(R.id.articleTitle)
        articleSubtitle = findViewById(R.id.articleSubtitle)
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.detailToolbar)
        detailScroll = findViewById(R.id.detailScroll)
        bodyContainer = findViewById(R.id.bodyContainer)
        progressBar = findViewById(R.id.progressBar)
        positionSeek = findViewById(R.id.positionSeek)
        playButton = findViewById(R.id.playButton)
        followButton = findViewById(R.id.followButton)
        stateView = findViewById(R.id.stateView)

        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        val appbarOnColor = MaterialColors.getColor(toolbar, R.attr.appbarOnColor)
        toolbar.post {
            toolbar.navigationIcon?.setTint(appbarOnColor)
        }

        playButton.setOnClickListener { viewModel.togglePlayback() }
        playButton.setOnLongClickListener {
            showFollowButton()
            true
        }
        followButton.setOnClickListener {
            viewModel.followIntent()?.let { startActivity(it) }
        }

        val root = findViewById<View>(R.id.detailRoot)
        root.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN && followButton.isVisible) {
                hideFollowButton()
                true
            } else {
                false
            }
        }
        onBackPressedDispatcher.addCallback(this) {
            if (followButton.isVisible) {
                hideFollowButton()
            } else {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        }

        positionSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) = Unit

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                userDragging = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                userDragging = false
                viewModel.onSeekRequested(seekBar.progress.toLong())
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { messageRes ->
                    Toast.makeText(this@ArticleDetailActivity, messageRes, Toast.LENGTH_SHORT).show()
                }
            }
        }
        viewModel.load()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.onScreenStopped()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_article_detail, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val state = viewModel.state.value
        val cacheItem = menu.findItem(R.id.actionCache)
        cacheItem?.isEnabled =
            state is ArticleDetailUiState.Content && state.cacheState != CacheUiState.CACHING
        cacheItem?.icon?.setTint(
            MaterialColors.getColor(findViewById(R.id.detailToolbar), R.attr.appbarOnColor),
        )
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.actionCache) {
            confirmCache()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun confirmCache() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.detail_cache_confirm_title)
            .setMessage(R.string.detail_cache_confirm_message)
            .setPositiveButton(R.string.detail_cache_confirm_ok) { _, _ -> viewModel.cacheArticle() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun render(state: ArticleDetailUiState) {
        when (state) {
            ArticleDetailUiState.Loading -> {
                hideContent()
                stateView.showLoading()
            }
            is ArticleDetailUiState.Error -> {
                hideContent()
                stateView.showError(getString(state.messageRes)) { viewModel.load() }
            }
            is ArticleDetailUiState.Empty -> {
                hideContent()
                stateView.showEmpty(getString(state.messageRes))
            }
            is ArticleDetailUiState.Content -> {
                stateView.hide()
                detailScroll.isVisible = true
                progressBar.isVisible = true
                playButton.isVisible = true
                playButton.contentDescription =
                    getString(if (state.isPlaying) R.string.detail_pause else R.string.detail_play)
                playButton.setImageResource(
                    if (state.isPlaying) R.drawable.ic_article_pause else R.drawable.ic_article_play,
                )
                if (!currentFollowable()) followButton.isVisible = false
                articleTitle.text = state.title
                articleSubtitle.text =
                    getString(R.string.article_subtitle_format, state.subtitle, item.date)
                renderBody(state)
                invalidateOptionsMenu()
            }
        }
    }

    private fun renderBody(state: ArticleDetailUiState.Content) {
        if (state.lines != renderedLines) {
            renderedLines = state.lines
            while (bodyContainer.childCount > 2) {
                bodyContainer.removeViewAt(2)
            }
            bodyLines.clear()
            state.lines.forEach { line ->
                val view = TextView(this).apply {
                    text = line
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, BODY_TEXT_SP)
                    setLineSpacing(0f, LINE_SPACING)
                    layoutParams = ViewGroup.MarginLayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(LINE_MARGIN_DP) }
                }
                bodyContainer.addView(view)
                bodyLines += view
            }
            renderedHighlight = -2
        }

        positionSeek.max = state.durationMs.toInt().coerceAtLeast(1)
        if (!userDragging) {
            positionSeek.progress = state.positionMs.toInt()
        }

        if (state.highlightedIndex != renderedHighlight) {
            renderedHighlight = state.highlightedIndex
            applyHighlight()
        }
    }

    private fun applyHighlight() {
        val primary = MaterialColors.getColor(
            bodyContainer,
            com.google.android.material.R.attr.colorPrimary,
        )
        val normal = MaterialColors.getColor(
            bodyContainer,
            com.google.android.material.R.attr.colorOnSurface,
        )
        bodyLines.forEachIndexed { index, view ->
            val highlighted = index == renderedHighlight
            view.setTextColor(if (highlighted) primary else normal)
            view.setTypeface(null, if (highlighted) Typeface.BOLD else Typeface.NORMAL)
        }
        bodyLines.getOrNull(renderedHighlight)?.let { target ->
            detailScroll.smoothScrollTo(0, target.top)
        }
    }

    private fun hideContent() {
        detailScroll.isVisible = false
        progressBar.isVisible = false
        playButton.isVisible = false
        followButton.isVisible = false
    }

    private fun currentFollowable(): Boolean {
        return (viewModel.state.value as? ArticleDetailUiState.Content)?.followable == true
    }

    private fun showFollowButton() {
        if (!currentFollowable()) return
        followButton.alpha = 0f
        followButton.translationY = dp(FOLLOW_OFFSET_DP).toFloat()
        followButton.isVisible = true
        followButton.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(FOLLOW_ANIM_MS)
            .start()
    }

    private fun hideFollowButton() {
        followButton.isVisible = false
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun parseItem(): LibraryItem? {
        val id = intent.getStringExtra(EXTRA_ID)?.takeIf { it.isNotBlank() } ?: return null
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: return null
        val category = intent.getStringExtra(EXTRA_CATEGORY)?.takeIf { it.isNotBlank() } ?: return null
        val date = intent.getStringExtra(EXTRA_DATE)?.takeIf { it.isNotBlank() } ?: return null
        val sourcePage = intent.getStringExtra(EXTRA_SOURCE_PAGE)?.takeIf { it.isNotBlank() } ?: return null
        val mp3Url = intent.getStringExtra(EXTRA_MP3_URL)?.takeIf { it.isNotBlank() } ?: return null
        return LibraryItem(
            id = id,
            title = title,
            date = date,
            category = category,
            categoryCn = intent.getStringExtra(EXTRA_CATEGORY_CN).orEmpty(),
            sourcePage = sourcePage,
            mp3Url = mp3Url,
            txtUrl = intent.getStringExtra(EXTRA_TXT_URL),
            lrcUrl = intent.getStringExtra(EXTRA_LRC_URL),
        )
    }

    companion object {
        private const val EXTRA_ID = "extra_article_id"
        private const val EXTRA_TITLE = "extra_article_title"
        private const val EXTRA_CATEGORY = "extra_article_category"
        private const val EXTRA_CATEGORY_CN = "extra_article_category_cn"
        private const val EXTRA_DATE = "extra_article_date"
        private const val EXTRA_SOURCE_PAGE = "extra_article_source_page"
        private const val EXTRA_MP3_URL = "extra_article_mp3_url"
        private const val EXTRA_TXT_URL = "extra_article_txt_url"
        private const val EXTRA_LRC_URL = "extra_article_lrc_url"

        private const val FOLLOW_ANIM_MS = 150L
        private const val LINE_SPACING = 1.5f
        private const val BODY_TEXT_SP = 17f
        private const val LINE_MARGIN_DP = 12
        private const val FOLLOW_OFFSET_DP = 24

        fun newIntent(context: Context, item: LibraryItem): Intent {
            val intent = Intent(context, ArticleDetailActivity::class.java)
                .putExtra(EXTRA_ID, item.id)
                .putExtra(EXTRA_TITLE, item.title)
                .putExtra(EXTRA_CATEGORY, item.category)
                .putExtra(EXTRA_CATEGORY_CN, item.categoryCn)
                .putExtra(EXTRA_DATE, item.date)
                .putExtra(EXTRA_SOURCE_PAGE, item.sourcePage)
                .putExtra(EXTRA_MP3_URL, item.mp3Url)
            item.txtUrl?.let { intent.putExtra(EXTRA_TXT_URL, it) }
            item.lrcUrl?.let { intent.putExtra(EXTRA_LRC_URL, it) }
            return intent
        }
    }
}
