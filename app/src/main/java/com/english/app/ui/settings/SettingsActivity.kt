package com.english.app.ui.settings

import android.os.Bundle
import android.widget.TextView
import com.english.app.R
import com.english.app.data.settings.PronSettings
import com.english.app.ui.common.UpNavigableActivity
import com.google.android.material.switchmaterial.SwitchMaterial

/** 设置页：承载评分开关、自动回放开关与版本信息；开关与跟读页共用 [PronSettings]。 */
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

        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        }.getOrDefault("")
        findViewById<TextView>(R.id.settingsVersionText).text =
            getString(R.string.settings_version_format, version)
    }
}
