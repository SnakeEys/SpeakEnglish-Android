package com.english.app.ui.mine

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.english.app.R

/** MINE TAB：最近跟读 / 跟读历史卡片与底部版本号。 */
class MineFragment : Fragment(R.layout.fragment_mine) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val versionText = view.findViewById<TextView>(R.id.mineVersionText)

        val version = versionName()
        if (version.isEmpty()) {
            versionText.isVisible = false
        } else {
            versionText.text = getString(R.string.mine_version_format, version)
        }
    }

    private fun versionName(): String = runCatching {
        requireContext().packageManager
            .getPackageInfo(requireContext().packageName, 0)
            .versionName
            .orEmpty()
    }.getOrDefault("")
}
