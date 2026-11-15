package com.english.app.ui.library

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.model.LibraryItem
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import com.english.app.ui.shadowing.ShadowingActivity
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.launch

class LibraryActivity : UpNavigableActivity() {

    private val viewModel: LibraryViewModel by lazy {
        ViewModelProvider(this)[LibraryViewModel::class.java]
    }

    private lateinit var content: View
    private lateinit var stateView: StateView
    private lateinit var noticeText: TextView
    private lateinit var categoryChips: ChipGroup
    private lateinit var libraryList: RecyclerView
    private lateinit var loadMoreButton: Button
    private lateinit var skippedText: TextView

    private val idToKey = mutableMapOf<Int, String?>()
    private var renderedKeys: List<String?> = emptyList()
    private var renderingChips = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_library)

        content = findViewById(R.id.libraryContent)
        stateView = findViewById(R.id.stateView)
        noticeText = findViewById(R.id.noticeText)
        categoryChips = findViewById(R.id.categoryChips)
        libraryList = findViewById(R.id.libraryList)
        loadMoreButton = findViewById(R.id.loadMoreButton)
        skippedText = findViewById(R.id.skippedText)

        libraryList.layoutManager = LinearLayoutManager(this)
        libraryList.adapter = LibraryAdapter(::openItem)
        loadMoreButton.setOnClickListener { viewModel.loadMore() }
        categoryChips.setOnCheckedStateChangeListener { _, checkedIds ->
            if (renderingChips) return@setOnCheckedStateChangeListener
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            if (!idToKey.containsKey(id)) return@setOnCheckedStateChangeListener
            viewModel.selectCategory(idToKey[id])
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
        viewModel.refresh()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_library, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.actionRefresh -> {
                viewModel.refresh()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun openItem(item: LibraryItem) {
        if (item.lrcUrl != null) {
            startActivity(ShadowingActivity.newIntentForRemote(this, item.id))
        } else {
            Toast.makeText(this, R.string.library_item_no_lrc, Toast.LENGTH_SHORT).show()
        }
    }

    private fun render(state: LibraryUiState) {
        when (state) {
            LibraryUiState.Loading -> {
                content.isVisible = false
                stateView.showLoading()
            }
            is LibraryUiState.Error -> {
                content.isVisible = false
                stateView.showError(getString(state.messageRes)) { viewModel.refresh() }
            }
            is LibraryUiState.Content -> {
                if (state.items.isEmpty()) {
                    content.isVisible = false
                    stateView.showEmpty(getString(R.string.library_empty))
                } else {
                    stateView.hide()
                    content.isVisible = true
                    (libraryList.adapter as LibraryAdapter).submitList(state.items)
                    renderChips(state.categories, state.selectedCategory)
                    noticeText.isVisible = state.noticeRes != null
                    noticeText.text = state.noticeRes?.let { getString(it) }.orEmpty()
                    loadMoreButton.isVisible = state.hasMore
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
            text = label
        }
        idToKey[chip.id] = key
        categoryChips.addView(chip)
    }
}
