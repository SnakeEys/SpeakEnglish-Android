package com.english.app.ui.history

import android.os.Bundle
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.english.app.R
import com.english.app.data.progress.articleProgressRepository
import com.english.app.domain.model.LibraryItem
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.common.UpNavigableActivity
import com.english.app.ui.shadowing.ShadowingActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** History：未完成 / 已完成双 TAB 列表。 */
class HistoryActivity : UpNavigableActivity() {

    private val viewModel: HistoryViewModel by viewModels()
    private val throttle = OperationThrottle()
    private val progressRepository by lazy { articleProgressRepository(this) }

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
        if (!throttle.tryAcquire("history_item")) return
        lifecycleScope.launch {
            val progress = withContext(Dispatchers.IO) { progressRepository.get(item.id) }
            if (progress?.completed != true) {
                startActivity(ShadowingActivity.newIntentForRemoteResume(this@HistoryActivity, item.id))
                return@launch
            }
            MaterialAlertDialogBuilder(this@HistoryActivity)
                .setTitle(R.string.history_restart_title)
                .setMessage(R.string.history_restart_message)
                .setPositiveButton(R.string.history_restart_confirm) { _, _ ->
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) {
                            progressRepository.reset(item.id, System.currentTimeMillis())
                        }
                        startActivity(
                            ShadowingActivity.newIntentForRemoteResume(
                                this@HistoryActivity,
                                item.id,
                            ),
                        )
                    }
                }
                .setNegativeButton(R.string.history_restart_cancel, null)
                .show()
        }
    }
}
