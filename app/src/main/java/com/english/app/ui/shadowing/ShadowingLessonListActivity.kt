package com.english.app.ui.shadowing

import android.os.Bundle
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import kotlinx.coroutines.launch

class ShadowingLessonListActivity : UpNavigableActivity() {

    private val viewModel: ShadowingLessonListViewModel by lazy {
        ViewModelProvider(this)[ShadowingLessonListViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_shadowing_lesson_list)

        val lessonList = findViewById<RecyclerView>(R.id.lessonList)
        val stateView = findViewById<StateView>(R.id.stateView)

        lessonList.layoutManager = LinearLayoutManager(this)
        lessonList.adapter = ShadowingLessonListAdapter { lessonId ->
            startActivity(ShadowingActivity.newIntent(this, lessonId))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        ShadowingLessonListUiState.Loading -> {
                            stateView.showLoading()
                            lessonList.isVisible = false
                        }
                        ShadowingLessonListUiState.Error -> {
                            stateView.showError(
                                getString(R.string.shadowing_lesson_list_error),
                            ) {
                                viewModel.refresh()
                            }
                            lessonList.isVisible = false
                        }
                        is ShadowingLessonListUiState.Content -> {
                            if (state.items.isEmpty()) {
                                stateView.showEmpty(
                                    getString(R.string.shadowing_lesson_list_empty),
                                )
                                lessonList.isVisible = false
                            } else {
                                stateView.hide()
                                lessonList.isVisible = true
                                (lessonList.adapter as ShadowingLessonListAdapter)
                                    .submitList(state.items)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }
}
