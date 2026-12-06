package com.english.app.data.pronunciation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelVersionCheckerPromptTest {

    @Test
    fun shouldCheckLocalModel_missingModelIsSkipped() {
        assertFalse(ModelVersionChecker.shouldCheckLocalModel(null))
    }

    @Test
    fun shouldCheckLocalModel_installedVersionIsChecked() {
        assertTrue(ModelVersionChecker.shouldCheckLocalModel("2026.11"))
    }

    @Test
    fun shouldCheckLocalModel_blankVersionIsChecked() {
        assertTrue(ModelVersionChecker.shouldCheckLocalModel(""))
    }
}