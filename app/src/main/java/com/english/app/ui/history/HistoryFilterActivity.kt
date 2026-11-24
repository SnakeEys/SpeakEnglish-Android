package com.english.app.ui.history

import android.os.Bundle
import android.widget.ImageButton
import android.widget.NumberPicker
import android.widget.TextView
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.ui.common.StateView
import com.english.app.ui.common.UpNavigableActivity
import com.english.app.ui.library.LibraryAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.launch

/** 跟读记录：按年月切换的月历、当天明细与当月统计。 */
class HistoryFilterActivity : UpNavigableActivity() {

    private val viewModel: HistoryFilterViewModel by viewModels()
    private val zone: ZoneId = ZoneId.systemDefault()
    private val itemNavigator by lazy { HistoryItemNavigator(this) }
    private val calendarAdapter = HistoryCalendarAdapter { date -> viewModel.selectDate(date) }
    private val dayAdapter = LibraryAdapter { row -> itemNavigator.open(row.item) }

    private lateinit var previousMonth: ImageButton
    private lateinit var nextMonth: ImageButton
    private lateinit var monthLabel: TextView
    private lateinit var calendarGrid: RecyclerView
    private lateinit var monthSummary: TextView
    private lateinit var dayTitle: TextView
    private lateinit var dayList: RecyclerView
    private lateinit var dayState: StateView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history_filter)

        previousMonth = findViewById(R.id.previousMonth)
        nextMonth = findViewById(R.id.nextMonth)
        monthLabel = findViewById(R.id.monthLabel)
        calendarGrid = findViewById(R.id.calendarGrid)
        monthSummary = findViewById(R.id.monthSummary)
        dayTitle = findViewById(R.id.dayTitle)
        dayList = findViewById(R.id.dayList)
        dayState = findViewById(R.id.dayState)

        calendarGrid.layoutManager = GridLayoutManager(this, CALENDAR_COLUMNS)
        calendarGrid.adapter = calendarAdapter

        dayList.layoutManager = LinearLayoutManager(this)
        dayList.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL).apply {
                setDrawable(
                    requireNotNull(
                        ContextCompat.getDrawable(this@HistoryFilterActivity, R.drawable.divider_list),
                    ),
                )
            },
        )
        dayList.adapter = dayAdapter

        monthLabel.setOnClickListener { showMonthPicker() }
        previousMonth.setOnClickListener { viewModel.showPreviousMonth() }
        nextMonth.setOnClickListener { viewModel.showNextMonth() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.reload()
    }

    private fun render(state: HistoryFilterUiState) {
        monthLabel.text = state.monthLabel
        previousMonth.isEnabled = state.canGoPrevious
        nextMonth.isEnabled = state.canGoNext
        calendarAdapter.submitList(state.cells)

        if (!state.loaded) {
            monthSummary.isVisible = false
            dayTitle.isVisible = false
            dayList.isVisible = false
            dayState.showLoading()
            return
        }

        val selectedDate = state.selectedDate
        if (selectedDate == null) {
            monthSummary.isVisible = true
            dayTitle.isVisible = false
            dayList.isVisible = false
            dayState.hide()
            monthSummary.text = if (state.monthHasHistory) {
                getString(
                    R.string.history_filter_month_stats,
                    state.stats.completed,
                    state.stats.inProgress,
                )
            } else {
                getString(R.string.history_filter_month_empty)
            }
            return
        }

        monthSummary.isVisible = false
        dayTitle.isVisible = true
        dayTitle.text = getString(
            R.string.history_filter_day_title_format,
            selectedDate.monthValue,
            selectedDate.dayOfMonth,
        )
        if (state.rows.isEmpty()) {
            dayList.isVisible = false
            dayState.showEmpty(getString(R.string.history_filter_day_empty))
        } else {
            dayState.hide()
            dayList.isVisible = true
            dayAdapter.submitList(state.rows)
        }
    }

    private fun showMonthPicker() {
        val currentMonth = YearMonth.now(zone)
        val selected = viewModel.state.value.month
        val dialogView = layoutInflater.inflate(R.layout.dialog_month_picker, null)
        val yearPicker = dialogView.findViewById<NumberPicker>(R.id.yearPicker)
        val monthPicker = dialogView.findViewById<NumberPicker>(R.id.monthPicker)

        yearPicker.minValue = MIN_YEAR
        yearPicker.maxValue = currentMonth.year
        yearPicker.value = selected.year
        yearPicker.setFormatter { value ->
            getString(R.string.history_filter_year_picker_format, value)
        }
        monthPicker.minValue = 1
        monthPicker.maxValue = 12
        monthPicker.value = selected.monthValue
        monthPicker.setFormatter { value ->
            getString(R.string.history_filter_month_picker_format, value)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.history_filter_pick_month)
            .setView(dialogView)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val picked = YearMonth.of(yearPicker.value, monthPicker.value)
                viewModel.setMonth(if (picked > currentMonth) currentMonth else picked)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private companion object {
        const val CALENDAR_COLUMNS = 7
        const val MIN_YEAR = 2000
    }
}
