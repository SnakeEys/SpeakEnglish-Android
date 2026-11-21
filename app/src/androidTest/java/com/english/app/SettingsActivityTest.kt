package com.english.app

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.data.settings.PronSettings
import com.english.app.ui.settings.SettingsActivity
import com.google.android.material.switchmaterial.SwitchMaterial
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsActivityTest {

    @Test
    fun toggle_persistsAndMarksPromptAnswered() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val settings = PronSettings.create(activity)
                val scoringSwitch = activity.findViewById<SwitchMaterial>(R.id.scoringSwitch)
                // 设备上可能残留 true：先把开关与偏好同时归零，确保下面的置 true 会触发监听。
                scoringSwitch.isChecked = false
                settings.setScoringEnabled(false)
                scoringSwitch.isChecked = true
                assertTrue(settings.scoringEnabled)
                assertTrue(settings.promptAnswered)
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<SwitchMaterial>(R.id.scoringSwitch).isChecked)
            }
        }
    }
}
