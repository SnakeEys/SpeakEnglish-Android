package com.english.app.ui.home

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.common.StateView
import com.english.app.ui.detail.ArticleDetailActivity
import com.english.app.ui.library.LibraryAdapter
import com.english.app.ui.library.LibraryCategoryOption
import com.english.app.ui.library.LibraryRow
import com.english.app.ui.library.LibraryUiState
import com.english.app.ui.library.LibraryViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.launch

class HomeActivity : AppCompatActivity() {

    private val viewModel: LibraryViewModel by lazy {
        ViewModelProvider(this)[LibraryViewModel::class.java]
    }

    private val throttle = OperationThrottle()

    private lateinit var content: View
    private lateinit var stateView: StateView
    private lateinit var noticeText: TextView
    private lateinit var categoryChips: ChipGroup
    private lateinit var libraryList: RecyclerView
    private lateinit var skippedText: TextView

    private val idToKey = mutableMapOf<Int, String?>()
    private var renderedKeys: List<String?> = emptyList()
    private var renderingChips = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        content = findViewById(R.id.libraryContent)
        stateView = findViewById(R.id.stateView)
        noticeText = findViewById(R.id.noticeText)
        categoryChips = findViewById(R.id.categoryChips)
        libraryList = findViewById(R.id.libraryList)
        skippedText = findViewById(R.id.skippedText)

        libraryList.layoutManager = LinearLayoutManager(this)
        libraryList.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL).apply {
                setDrawable(
                    requireNotNull(
                        ContextCompat.getDrawable(this@HomeActivity, R.drawable.divider_list),
                    ),
                )
            },
        )
        libraryList.adapter = LibraryAdapter(::openItem)
        libraryList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val lastVisible = layoutManager.findLastVisibleItemPosition()
                val total = recyclerView.adapter?.itemCount ?: return
                if (lastVisible >= total - 1 - LOAD_MORE_THRESHOLD &&
                    throttle.tryAcquire("load_more")
                ) {
                    viewModel.loadMore()
                }
            }
        })
        categoryChips.setOnCheckedStateChangeListener { _, checkedIds ->
            if (renderingChips) return@setOnCheckedStateChangeListener
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            if (!idToKey.containsKey(id)) return@setOnCheckedStateChangeListener
            if (throttle.tryAcquire("chips")) viewModel.selectCategory(idToKey[id])
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { messageRes ->
                    Toast.makeText(this@HomeActivity, messageRes, Toast.LENGTH_SHORT).show()
                }
            }
        }
        viewModel.start()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_library, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.actionRefresh -> {
                if (throttle.tryAcquire("refresh")) viewModel.refreshManually()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun openItem(row: LibraryRow) {
        if (!throttle.tryAcquire("item")) return
        startActivity(ArticleDetailActivity.newIntent(this, row.item))
    }

    private fun render(state: LibraryUiState) {
        when (state) {
            LibraryUiState.Loading -> {
                content.isVisible = false
                stateView.showLoading()
            }
            is LibraryUiState.Error -> {
                content.isVisible = false
                stateView.showError(getString(state.messageRes)) { viewModel.refreshManually() }
            }
            is LibraryUiState.Content -> {
                if (state.rows.isEmpty()) {
                    content.isVisible = false
                    stateView.showEmpty(getString(R.string.library_empty))
                } else {
                    stateView.hide()
                    content.isVisible = true
                    (libraryList.adapter as LibraryAdapter).submitList(state.rows)
                    renderChips(state.categories, state.selectedCategory)
                    noticeText.isVisible = state.noticeRes != null
                    noticeText.text = state.noticeRes?.let { getString(it) }.orEmpty()
                    skippedText.isVisible = state.skippedCount > 0
                    skippedText.text = if (state.skippedCount > 0) {
                        getString(R.string.library_skipped_format, state.skippedCount)
                    } else {
                        ""
                    }
                }
            }
        }
    }

    private fun renderChips(categories: List<LibraryCategoryOption>, selected: String?) {
        val keys = listOf<String?>(null) + categories.map { it.key }
        if (keys != renderedKeys) {
            renderedKeys = keys
            renderingChips = true
            categoryChips.removeAllViews()
            idToKey.clear()
            addChip(getString(R.string.library_category_all), null)
            categories.forEach { addChip(it.label, it.key) }
            renderingChips = false
        }
        renderingChips = true
        for (index in 0 until categoryChips.childCount) {
            val chip = categoryChips.getChildAt(index) as Chip
            chip.isChecked = idToKey[chip.id] == selected
        }
        renderingChips = false
    }

    private fun addChip(label: String, key: String?) {
        val chip = Chip(this).apply {
            id = View.generateViewId()
            isCheckable = true
            setCheckedIconVisible(false)
            text = label
            setChipStrokeWidth(resources.displayMetrics.density)
            setChipStrokeColor(
                ContextCompat.getColorStateList(context, R.color.chip_stroke_color),
            )
            setChipBackgroundColor(
                ContextCompat.getColorStateList(context, R.color.chip_background_color),
            )
            setTextColor(ContextCompat.getColorStateList(context, R.color.chip_text_color))
        }
        idToKey[chip.id] = key
        categoryChips.addView(chip)
    }

    private companion object {
        const val LOAD_MORE_THRESHOLD = 4
    }
}
