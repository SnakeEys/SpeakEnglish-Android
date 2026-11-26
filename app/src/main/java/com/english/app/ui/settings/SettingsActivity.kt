package com.english.app.ui.settings

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.data.pronunciation.ModelDownloadManager
import com.english.app.data.pronunciation.ModelDownloadState
import com.english.app.data.pronunciation.ModelState
import com.english.app.data.pronunciation.PronunciationModels
import com.english.app.data.pronunciation.PronunciationProvider
import com.english.app.data.settings.PronSettings
import com.english.app.ui.common.UpNavigableActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.launch

/**
 * 设置页：承载评分开关、自动回放开关、评分模型状态与版本信息；
 * 开关与跟读页共用 [PronSettings]。
 */
class SettingsActivity : UpNavigableActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        supportActionBar?.title = getString(R.string.settings_title)

        val settings = PronSettings.create(applicationContext)
        val scoringSwitch = findViewById<SwitchMaterial>(R.id.scoringSwitch)
        scoringSwitch.isChecked = settings.scoringEnabled
        scoringSwitch.setOnCheckedChangeListener { _, checked ->
            settings.setScoringEnabled(checked)
            settings.setPromptAnswered()
        }

        val autoReplaySwitch = findViewById<SwitchMaterial>(R.id.autoReplaySwitch)
        autoReplaySwitch.isChecked = settings.autoReplayEnabled
        autoReplaySwitch.setOnCheckedChangeListener { _, checked ->
            settings.setAutoReplayEnabled(checked)
        }

        val manager = ModelDownloadManager.get(applicationContext)
        val models = PronunciationProvider.models(applicationContext)
        renderModelStatus(manager, models)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { manager.state.collect { renderModelStatus(manager, models) } }
                launch { models.state.collect { renderModelStatus(manager, models) } }
            }
        }

        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        }.getOrDefault("")
        findViewById<TextView>(R.id.settingsVersionText).text =
            getString(R.string.settings_version_format, version)
    }

    private fun renderModelStatus(
        manager: ModelDownloadManager,
        models: PronunciationModels,
    ) {
        val status = findViewById<TextView>(R.id.settingsModelStatus)
        val retry = findViewById<MaterialButton>(R.id.settingsModelRetry)
        retry.visibility = View.GONE
        status.text = when (val download = manager.state.value) {
            is ModelDownloadState.Downloading ->
                getString(R.string.settings_model_downloading_format, download.percent)
            ModelDownloadState.Verifying -> getString(R.string.settings_model_verifying)
            ModelDownloadState.Installing -> getString(R.string.settings_model_installing)
            is ModelDownloadState.Completed ->
                getString(R.string.settings_model_ready_format, download.version)
            is ModelDownloadState.Failed -> {
                retry.visibility = View.VISIBLE
                getString(R.string.settings_model_failed_format, download.message)
            }
            ModelDownloadState.Idle -> when (val state = models.state.value) {
                is ModelState.Ready -> getString(R.string.settings_model_ready_format, state.version)
                else -> getString(R.string.settings_model_none)
            }
        }
        retry.setOnClickListener { manager.retry() }
    }
}
