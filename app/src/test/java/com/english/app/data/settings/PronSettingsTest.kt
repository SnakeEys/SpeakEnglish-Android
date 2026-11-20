package com.english.app.data.settings

import com.english.app.data.progress.FakeSharedPreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PronSettingsTest {

    @Test
    fun defaultsAreDisabledAndUnanswered() {
        val settings = PronSettings(FakeSharedPreferences())

        assertFalse(settings.scoringEnabled)
        assertFalse(settings.promptAnswered)
    }

    @Test
    fun setScoringEnabled_persistsAndReadsBack() {
        val prefs = FakeSharedPreferences()
        PronSettings(prefs).setScoringEnabled(true)

        assertTrue(PronSettings(prefs).scoringEnabled)
        // 已问过不等于已启用：两个键互不串联。
        assertFalse(PronSettings(prefs).promptAnswered)
    }

    @Test
    fun setPromptAnswered_persistsWithoutEnablingScoring() {
        val prefs = FakeSharedPreferences()
        PronSettings(prefs).setPromptAnswered()

        assertTrue(PronSettings(prefs).promptAnswered)
        assertFalse(PronSettings(prefs).scoringEnabled)
    }
}
