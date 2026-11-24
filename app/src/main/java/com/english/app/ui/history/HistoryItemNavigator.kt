package com.english.app.ui.history

import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.english.app.R
import com.english.app.data.progress.ArticleProgressRepository
import com.english.app.data.progress.articleProgressRepository
import com.english.app.domain.model.LibraryItem
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.shadowing.ShadowingActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 历史页与筛选页共用：未完成直达跟读，已完成先确认再从第 1 段开始。 */
class HistoryItemNavigator(
    private val activity: AppCompatActivity,
    private val progressRepository: ArticleProgressRepository =
        articleProgressRepository(activity),
) {

    private val throttle = OperationThrottle()

    fun open(item: LibraryItem) {
        if (!throttle.tryAcquire(THROTTLE_KEY)) return
        activity.lifecycleScope.launch {
            val progress = withContext(Dispatchers.IO) { progressRepository.get(item.id) }
            if (progress?.completed != true) {
                activity.startActivity(
                    ShadowingActivity.newIntentForRemoteResume(activity, item.id),
                )
                return@launch
            }
            MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.history_restart_title)
                .setMessage(R.string.history_restart_message)
                .setPositiveButton(R.string.history_restart_confirm) { _, _ ->
                    activity.startActivity(
                        ShadowingActivity.newIntentForRemoteResume(activity, item.id),
                    )
                }
                .setNegativeButton(R.string.history_restart_cancel, null)
                .show()
        }
    }

    private companion object {
        const val THROTTLE_KEY = "history_item"
    }
}
