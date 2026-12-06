package com.english.app.ui.mine

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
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
import com.english.app.ui.wordbook.WordBookActivity
import java.time.DayOfWeek
import kotlinx.coroutines.launch

/** MINE TAB：最近跟读与跟读历史卡片。 */
class MineFragment : Fragment(R.layout.fragment_mine) {

    private val viewModel: MineViewModel by viewModels()
    private val throttle = OperationThrottle()
    private val heatmapAdapter = PracticeHeatmapAdapter()
    private var currentState = MineUiState()

    private lateinit var recentTitle: TextView
    private lateinit var recentTime: TextView
    private lateinit var recentEmpty: TextView
    private lateinit var historyLabel: TextView
    private lateinit var historyWeekdays: LinearLayout
    private lateinit var historyHeatmap: RecyclerView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        recentTitle = view.findViewById(R.id.recentTitle)
        recentTime = view.findViewById(R.id.recentTime)
        recentEmpty = view.findViewById(R.id.recentEmpty)
        historyLabel = view.findViewById(R.id.historyMonth)
        historyWeekdays = view.findViewById(R.id.historyWeekdays)
        historyHeatmap = view.findViewById(R.id.historyHeatmap)
        historyHeatmap.layoutManager = GridLayoutManager(requireContext(), 7)
        historyHeatmap.adapter = heatmapAdapter
        historyHeatmap.isNestedScrollingEnabled = false

        view.findViewById<View>(R.id.recentCard).setOnClickListener { openRecent() }
        view.findViewById<View>(R.id.historyCard).setOnClickListener { openHistory() }
        view.findViewById<View>(R.id.wordbookCard).setOnClickListener { openWordBook() }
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
        historyLabel.text = getString(R.string.mine_last_seven_days)
        if (state.weekdays.size == historyWeekdays.childCount) {
            state.weekdays.forEachIndexed { index, day ->
                (historyWeekdays.getChildAt(index) as TextView).text =
                    getString(weekdayLabelRes(day))
            }
        }
        heatmapAdapter.submitList(state.heatmap)
    }

    private fun weekdayLabelRes(day: DayOfWeek): Int = when (day) {
        DayOfWeek.MONDAY -> R.string.mine_weekday_mon
        DayOfWeek.TUESDAY -> R.string.mine_weekday_tue
        DayOfWeek.WEDNESDAY -> R.string.mine_weekday_wed
        DayOfWeek.THURSDAY -> R.string.mine_weekday_thu
        DayOfWeek.FRIDAY -> R.string.mine_weekday_fri
        DayOfWeek.SATURDAY -> R.string.mine_weekday_sat
        DayOfWeek.SUNDAY -> R.string.mine_weekday_sun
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

    private fun openWordBook() {
        if (!throttle.tryAcquire("mine_wordbook")) return
        startActivity(Intent(requireContext(), WordBookActivity::class.java))
    }

    private fun openHistoryFilter() {
        if (!throttle.tryAcquire("mine_history_filter")) return
        startActivity(Intent(requireContext(), HistoryFilterActivity::class.java))
    }
}
