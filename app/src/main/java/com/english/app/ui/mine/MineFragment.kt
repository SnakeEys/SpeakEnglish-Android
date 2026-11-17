package com.english.app.ui.mine

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.english.app.R
import com.english.app.data.progress.articleProgressRepository
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.history.HistoryActivity
import com.english.app.ui.shadowing.ShadowingActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** MINE TAB：History / Recent 入口与底部版本号。 */
class MineFragment : Fragment(R.layout.fragment_mine) {

    private val throttle = OperationThrottle()

    private lateinit var versionText: TextView
    private lateinit var recentEntry: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        versionText = view.findViewById(R.id.mineVersionText)
        recentEntry = view.findViewById(R.id.mineRecentEntry)

        val version = versionName()
        if (version.isEmpty()) {
            versionText.isVisible = false
        } else {
            versionText.text = getString(R.string.mine_version_format, version)
        }

        recentEntry.setOnClickListener { openRecent() }
        view.findViewById<View>(R.id.mineHistoryEntry).setOnClickListener {
            if (throttle.tryAcquire("history")) {
                startActivity(Intent(requireContext(), HistoryActivity::class.java))
            }
        }
    }

    private fun versionName(): String = runCatching {
        requireContext().packageManager
            .getPackageInfo(requireContext().packageName, 0)
            .versionName
            .orEmpty()
    }.getOrDefault("")

    private fun openRecent() {
        if (!throttle.tryAcquire("recent")) return
        val context = context ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val progress = withContext(Dispatchers.IO) {
                articleProgressRepository(context).latestInProgress()
            }
            if (progress == null) {
                Toast.makeText(context, R.string.mine_recent_empty, Toast.LENGTH_SHORT).show()
            } else {
                startActivity(
                    ShadowingActivity.newIntentForRemoteResume(context, progress.articleId),
                )
            }
        }
    }
}
