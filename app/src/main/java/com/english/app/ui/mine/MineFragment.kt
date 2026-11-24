package com.english.app.ui.mine

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.history.PracticeTimeFormatter
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.history.HistoryActivity
import com.english.app.ui.history.HistoryFilterActivity
import com.english.app.ui.shadowing.ShadowingActivity
import kotlinx.coroutines.launch

/** MINE TAB：最近跟读 / 跟读历史卡片与底部版本号。 */
class MineFragment : Fragment(R.layout.fragment_mine) {

    private val viewModel: MineViewModel by viewModels()
    private val throttle = OperationThrottle()
    private val heatmapAdapter = PracticeHeatmapAdapter()
    private var currentState = MineUiState()

    private lateinit var versionText: TextView
    private lateinit var recentTitle: TextView
    private lateinit var recentTime: TextView
    private lateinit var recentEmpty: TextView
    private lateinit var historyMonth: TextView
    private lateinit var historyHeatmap: RecyclerView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        versionText = view.findViewById(R.id.mineVersionText)
        recentTitle = view.findViewById(R.id.recentTitle)
        recentTime = view.findViewById(R.id.recentTime)
        recentEmpty = view.findViewById(R.id.recentEmpty)
        historyMonth = view.findViewById(R.id.historyMonth)
        historyHeatmap = view.findViewById(R.id.historyHeatmap)
        historyHeatmap.layoutManager = GridLayoutManager(requireContext(), 7)
        historyHeatmap.adapter = heatmapAdapter
        historyHeatmap.isNestedScrollingEnabled = false

        val version = versionName()
        if (version.isEmpty()) {
            versionText.isVisible = false
        } else {
            versionText.text = getString(R.string.mine_version_format, version)
        }

        view.findViewById<View>(R.id.recentCard).setOnClickListener { openRecent() }
        view.findViewById<View>(R.id.historyCard).setOnClickListener { openHistory() }
        view.findViewById<View>(R.id.historyMore).setOnClickListener { openHistory() }
        view.findViewById<View>(R.id.historyMoreFilter).setOnClickListener {
            openHistoryFilter()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { render(it) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.reload()
    }

    private fun render(state: MineUiState) {
        currentState = state
        val recent = state.recent
        recentTitle.isVisible = recent != null
        recentTime.isVisible = recent != null
        recentEmpty.isVisible = state.loaded && recent == null
        if (recent != null) {
            recentTitle.text = recent.title
            recentTime.text = getString(
                R.string.history_practiced_at_format,
                PracticeTimeFormatter.format(recent.practicedAtMs),
            )
        }
        historyMonth.text = state.monthLabel
        heatmapAdapter.submitList(state.heatmap)
    }

    private fun openRecent() {
        val recent = currentState.recent ?: return
        if (!throttle.tryAcquire("mine_recent")) return
        startActivity(
            ShadowingActivity.newIntentForRemoteResume(requireContext(), recent.articleId),
        )
    }

    private fun openHistory() {
        if (!throttle.tryAcquire("mine_history")) return
        startActivity(Intent(requireContext(), HistoryActivity::class.java))
    }

    private fun openHistoryFilter() {
        if (!throttle.tryAcquire("mine_history_filter")) return
        startActivity(Intent(requireContext(), HistoryFilterActivity::class.java))
    }

    private fun versionName(): String = runCatching {
        requireContext().packageManager
            .getPackageInfo(requireContext().packageName, 0)
            .versionName
            .orEmpty()
    }.getOrDefault("")
}
