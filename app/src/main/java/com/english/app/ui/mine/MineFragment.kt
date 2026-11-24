package com.english.app.ui.mine

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.domain.history.PracticeTimeFormatter
import kotlinx.coroutines.launch

/** MINE TAB：最近跟读 / 跟读历史卡片与底部版本号。 */
class MineFragment : Fragment(R.layout.fragment_mine) {

    private val viewModel: MineViewModel by viewModels()

    private lateinit var versionText: TextView
    private lateinit var recentTitle: TextView
    private lateinit var recentTime: TextView
    private lateinit var recentEmpty: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        versionText = view.findViewById(R.id.mineVersionText)
        recentTitle = view.findViewById(R.id.recentTitle)
        recentTime = view.findViewById(R.id.recentTime)
        recentEmpty = view.findViewById(R.id.recentEmpty)

        val version = versionName()
        if (version.isEmpty()) {
            versionText.isVisible = false
        } else {
            versionText.text = getString(R.string.mine_version_format, version)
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
    }

    private fun versionName(): String = runCatching {
        requireContext().packageManager
            .getPackageInfo(requireContext().packageName, 0)
            .versionName
            .orEmpty()
    }.getOrDefault("")
}
