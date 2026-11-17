package com.english.app.ui.history

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.common.StateView
import com.english.app.ui.library.LibraryAdapter
import kotlinx.coroutines.launch

class HistoryListFragment : Fragment(R.layout.fragment_history_list) {

    private val tab: HistoryTab by lazy {
        val name = requireArguments().getString(ARG_TAB)
        requireNotNull(name).let { HistoryTab.valueOf(it) }
    }

    private val viewModel: HistoryViewModel by activityViewModels()
    private val throttle = OperationThrottle()

    private lateinit var list: RecyclerView
    private lateinit var stateView: StateView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        list = view.findViewById(R.id.historyList)
        stateView = view.findViewById(R.id.stateView)

        list.layoutManager = LinearLayoutManager(requireContext())
        list.addItemDecoration(
            DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL).apply {
                setDrawable(
                    requireNotNull(
                        ContextCompat.getDrawable(requireContext(), R.drawable.divider_list),
                    ),
                )
            },
        )
        list.adapter = LibraryAdapter { row ->
            (activity as? HistoryActivity)?.openItem(row.item)
        }
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val lastVisible = layoutManager.findLastVisibleItemPosition()
                val total = recyclerView.adapter?.itemCount ?: return
                if (lastVisible >= total - 1 - LOAD_MORE_THRESHOLD &&
                    throttle.tryAcquire("history_more_$tab")
                ) {
                    viewModel.loadMore(tab)
                }
            }
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    private fun render(state: HistoryUiState) {
        if (!state.loaded) {
            stateView.showLoading()
            return
        }
        val rows = if (tab == HistoryTab.IN_PROGRESS) state.inProgress else state.completed
        if (rows.isEmpty()) {
            list.visibility = View.INVISIBLE
            stateView.showEmpty(
                getString(
                    if (tab == HistoryTab.IN_PROGRESS) {
                        R.string.history_in_progress_empty
                    } else {
                        R.string.history_completed_empty
                    },
                ),
            )
        } else {
            stateView.hide()
            list.visibility = View.VISIBLE
            (list.adapter as LibraryAdapter).submitList(rows)
        }
    }

    companion object {
        private const val ARG_TAB = "arg_tab"
        private const val LOAD_MORE_THRESHOLD = 4

        fun newInstance(tab: HistoryTab): HistoryListFragment =
            HistoryListFragment().apply {
                arguments = Bundle().apply { putString(ARG_TAB, tab.name) }
            }
    }
}
