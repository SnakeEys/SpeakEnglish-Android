package com.english.app.ui.history

import android.os.Bundle
import androidx.activity.viewModels
import androidx.viewpager2.widget.ViewPager2
import com.english.app.R
import com.english.app.domain.model.LibraryItem
import com.english.app.ui.common.UpNavigableActivity
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

/** History：未完成 / 已完成双 TAB 列表。 */
class HistoryActivity : UpNavigableActivity() {

    private val viewModel: HistoryViewModel by viewModels()
    private val itemNavigator by lazy { HistoryItemNavigator(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        val tabs = findViewById<TabLayout>(R.id.historyTabs)
        val pager = findViewById<ViewPager2>(R.id.historyPager)
        pager.adapter = HistoryPagerAdapter(this)
        TabLayoutMediator(tabs, pager) { tab, position ->
            tab.text = getString(
                if (position == 0) R.string.history_tab_in_progress
                else R.string.history_tab_completed,
            )
        }.attach()
        pager.currentItem = 0
    }

    override fun onStart() {
        super.onStart()
        viewModel.reload()
    }

    /** 未完成直达跟读；已完成先确认，确认后重置进度再进入。 */
    fun openItem(item: LibraryItem) {
        itemNavigator.open(item)
    }
}
