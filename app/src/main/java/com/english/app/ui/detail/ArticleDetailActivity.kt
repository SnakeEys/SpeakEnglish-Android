package com.english.app.ui.detail

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.isNotEmpty
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.data.audio.HeadphoneDetector
import com.english.app.data.settings.FollowEntryMode
import com.english.app.domain.detail.PlaybackTimeFormatter
import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.ShadowingState
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import com.english.app.ui.shadowing.streaming.StreamingShadowingActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class ArticleDetailActivity : UpNavigableActivity() {

    private val item: LibraryItem by lazy { requireNotNull(parseItem()) }

    private val headphoneDetector: HeadphoneDetector by lazy {
        HeadphoneDetector(getSystemService(Context.AUDIO_SERVICE) as AudioManager)
    }

    private val viewModel: ArticleDetailViewModel by lazy {
        ViewModelProvider(
            this,
            ArticleDetailViewModel.Factory(application, item),
        )[ArticleDetailViewModel::class.java]
    }

    private lateinit var articleTitle: TextView
    private lateinit var articleSubtitle: TextView
    private lateinit var shadowingStateIcon: ImageView
    private lateinit var shadowingStateText: TextView
    private lateinit var detailScroll: NestedScrollView
    private lateinit var bodyContainer: LinearLayout
    private lateinit var detailContent: View
    private lateinit var titleHeader: View
    private lateinit var detailToolbar: androidx.appcompat.widget.Toolbar
    private lateinit var controlBar: View
    private lateinit var controlPlay: ImageButton
    private lateinit var controlTime: TextView
    private lateinit var controlFollow: MaterialButton
    private lateinit var positionSeek: SeekBar
    private lateinit var stateView: StateView

    private val bodyLines = mutableListOf<TextView>()
    private var renderedLines: List<String> = emptyList()
    private var renderedHighlight = -2
    private var userDragging = false
    private var controlBarInsetPx = 0
    private var lastUserTouchAt = 0L
    private var currentTitle = ""
    private var appbarOnColor = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (parseItem() == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_article_detail)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        articleTitle = findViewById(R.id.articleTitle)
        articleSubtitle = findViewById(R.id.articleSubtitle)
        shadowingStateIcon = findViewById(R.id.detailShadowingStateIcon)
        shadowingStateText = findViewById(R.id.detailShadowingStateText)
        detailToolbar = findViewById(R.id.detailToolbar)
        titleHeader = findViewById(R.id.titleHeader)
        detailScroll = findViewById(R.id.detailScroll)
        bodyContainer = findViewById(R.id.bodyContainer)
        detailContent = findViewById(R.id.detailContent)
        controlBar = findViewById(R.id.controlBar)
        controlPlay = findViewById(R.id.controlPlay)
        controlTime = findViewById(R.id.controlTime)
        controlFollow = findViewById(R.id.controlFollow)
        positionSeek = findViewById(R.id.positionSeek)
        stateView = findViewById(R.id.stateView)

        setSupportActionBar(detailToolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        appbarOnColor = MaterialColors.getColor(detailToolbar, R.attr.appbarOnColor)
        detailToolbar.setTitleTextColor(appbarOnColor)
        detailToolbar.post {
            detailToolbar.navigationIcon?.setTint(appbarOnColor)
        }
        detailScroll.setOnScrollChangeListener { _, _, _, _, _ -> updateCollapsedTitle() }

        controlBar.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val height = bottom - top
            if (height <= 0 || height == controlBarInsetPx) return@addOnLayoutChangeListener
            controlBarInsetPx = height
            bodyContainer.updatePadding(bottom = height + dp(16))
        }
        ViewCompat.setOnApplyWindowInsetsListener(controlBar) { view, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            view.updatePadding(bottom = bottom)
            insets
        }

        controlPlay.setOnClickListener { viewModel.togglePlayback() }
        controlFollow.setOnClickListener { openFollowEntry() }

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

    override fun onStart() {
        super.onStart()
        viewModel.onScreenStarted()
        viewModel.refreshShadowingState()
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

    private fun openFollowEntry() {
        when (viewModel.followEntryMode) {
            FollowEntryMode.INTENSIVE -> launchIntensiveFollow()
            FollowEntryMode.STREAMING -> launchStreamingFollow(remember = false)
            FollowEntryMode.ASK -> showFollowEntryDialog()
        }
    }

    private fun showFollowEntryDialog() {
        val content = layoutInflater.inflate(R.layout.dialog_follow_entry, null)
        val remember = content.findViewById<CheckBox>(R.id.followEntryRemember)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.follow_entry_title)
            .setSingleChoiceItems(R.array.follow_entry_options, 0, null)
            .setView(content)
            .setPositiveButton(R.string.follow_entry_confirm) { dialog, _ ->
                val which = (dialog as? AlertDialog)?.listView?.checkedItemPosition ?: 0
                if (which == 1) {
                    launchStreamingFollow(remember = remember.isChecked)
                } else {
                    launchIntensiveFollow(remember = remember.isChecked)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun launchIntensiveFollow(remember: Boolean = false) {
        val intent = viewModel.followIntent() ?: return
        startActivity(intent)
        if (remember) viewModel.rememberFollowEntryMode(FollowEntryMode.INTENSIVE)
    }

    private fun launchStreamingFollow(remember: Boolean) {
        if (!headphoneDetector.hasHeadphoneOutput()) {
            showNoHeadphoneDialog()
            return
        }
        startActivity(StreamingShadowingActivity.newIntent(this, item.id))
        if (remember) viewModel.rememberFollowEntryMode(FollowEntryMode.STREAMING)
    }

    private fun showNoHeadphoneDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.follow_entry_need_headphone_title)
            .setMessage(R.string.follow_entry_need_headphone_message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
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
                controlBar.isVisible = true
                controlPlay.contentDescription =
                    getString(if (state.isPlaying) R.string.detail_pause else R.string.detail_play)
                controlPlay.setImageResource(
                    if (state.isPlaying) R.drawable.ic_article_pause else R.drawable.ic_article_play,
                )
                controlFollow.isVisible = state.followable
                controlTime.text = getString(
                    R.string.detail_time_progress_format,
                    PlaybackTimeFormatter.format(state.positionMs),
                    PlaybackTimeFormatter.format(state.durationMs),
                )
                articleTitle.text = state.title
                currentTitle = state.title
                articleSubtitle.text =
                    getString(R.string.article_subtitle_format, state.subtitle, item.date)
                renderShadowingState(state.shadowingState)
                renderBody(state)
                titleHeader.post { updateCollapsedTitle() }
                invalidateOptionsMenu()
            }
        }
    }

    private fun renderShadowingState(state: ShadowingState) {
        val iconRes = when (state) {
            ShadowingState.NOT_STARTED -> R.drawable.ic_state_not_started
            ShadowingState.IN_PROGRESS -> R.drawable.ic_state_in_progress
            ShadowingState.COMPLETED -> R.drawable.ic_state_completed
        }
        val textRes = when (state) {
            ShadowingState.NOT_STARTED -> R.string.shadowing_state_not_started
            ShadowingState.IN_PROGRESS -> R.string.shadowing_state_in_progress
            ShadowingState.COMPLETED -> R.string.shadowing_state_completed
        }
        shadowingStateIcon.setImageResource(iconRes)
        shadowingStateIcon.contentDescription = getString(textRes)
        shadowingStateIcon.imageTintList = ColorStateList.valueOf(appbarOnColor)
        shadowingStateText.setText(textRes)
    }

    private fun renderBody(state: ArticleDetailUiState.Content) {
        if (state.lines != renderedLines) {
            renderedLines = state.lines
            while (bodyContainer.isNotEmpty()) {
                bodyContainer.removeViewAt(bodyContainer.childCount - 1)
            }
            bodyLines.clear()
            val tappable = state.followable
            state.lines.forEachIndexed { index, line ->
                val view = TextView(this).apply {
                    text = line
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, BODY_TEXT_SP)
                    setLineSpacing(0f, LINE_SPACING)
                    layoutParams = ViewGroup.MarginLayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(LINE_MARGIN_DP) }
                    if (tappable) {
                        isClickable = true
                        isFocusable = true
                        setOnClickListener { viewModel.onLineTapped(index) }
                    }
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
        val target = bodyLines.getOrNull(renderedHighlight) ?: return
        // 用户刚结束拖拽/点击时不接管阅读位置，避免两股滚动打架。
        if (isUserScrolling()) return
        val scrollTarget = LrcScrollPolicy.targetScroll(
            // 行位置换算到滚动内容坐标系（正文容器在内容根内可能有偏移）。
            lineTop = bodyContainer.top + target.top,
            lineHeight = target.height,
            scrollY = detailScroll.scrollY,
            viewportHeight = detailScroll.height,
            contentHeight = detailContent.height,
        ) ?: return
        detailScroll.smoothScrollTo(0, scrollTarget)
    }

    /** 正文标题完全滚出顶部栏下方后由顶部栏接管标题，重新可见时清除。 */
    private fun updateCollapsedTitle() {
        if (currentTitle.isEmpty()) {
            detailToolbar.title = null
            return
        }
        val titleLocation = IntArray(2)
        articleTitle.getLocationOnScreen(titleLocation)
        val toolbarLocation = IntArray(2)
        detailToolbar.getLocationOnScreen(toolbarLocation)
        val titleBottom = titleLocation[1] + articleTitle.height
        val toolbarBottom = toolbarLocation[1] + detailToolbar.height
        detailToolbar.title = if (titleBottom <= toolbarBottom) currentTitle else null
    }

    private fun isUserScrolling(): Boolean =
        SystemClock.uptimeMillis() - lastUserTouchAt < USER_SCROLL_QUIET_MS

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> lastUserTouchAt = SystemClock.uptimeMillis()

            else -> Unit
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun hideContent() {
        detailScroll.isVisible = false
        controlBar.isVisible = false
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

        private const val LINE_SPACING = 1.5f
        private const val BODY_TEXT_SP = 17f
        private const val LINE_MARGIN_DP = 12

        /** 用户最后一次触摸后的静默窗口：窗口内不改写阅读位置。 */
        private const val USER_SCROLL_QUIET_MS = 600L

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
