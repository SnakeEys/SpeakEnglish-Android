package com.english.app.ui.lessonlist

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
import com.english.app.ui.practice.PracticeActivity
import kotlinx.coroutines.launch

class LessonListActivity : UpNavigableActivity() {

    private val viewModel: LessonListViewModel by lazy {
        ViewModelProvider(this)[LessonListViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lesson_list)

        val lessonList = findViewById<RecyclerView>(R.id.lessonList)
        val stateView = findViewById<StateView>(R.id.stateView)

        lessonList.layoutManager = LinearLayoutManager(this)
        lessonList.adapter = LessonListAdapter { lessonId ->
            startActivity(PracticeActivity.newIntent(this, lessonId))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        LessonListUiState.Loading -> {
                            stateView.showLoading()
                            lessonList.isVisible = false
                        }
                        LessonListUiState.Error -> {
                            stateView.showError(getString(R.string.lesson_list_error)) {
                                viewModel.refresh()
                            }
                            lessonList.isVisible = false
                        }
                        is LessonListUiState.Content -> {
                            if (state.items.isEmpty()) {
                                stateView.showEmpty(getString(R.string.lesson_list_empty))
                                lessonList.isVisible = false
                            } else {
                                stateView.hide()
                                lessonList.isVisible = true
                                (lessonList.adapter as LessonListAdapter)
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
