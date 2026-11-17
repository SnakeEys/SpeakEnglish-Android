package com.english.app.ui.history

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

class HistoryPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 2

    override fun createFragment(position: Int): Fragment =
        HistoryListFragment.newInstance(
            if (position == 0) HistoryTab.IN_PROGRESS else HistoryTab.COMPLETED,
        )
}
