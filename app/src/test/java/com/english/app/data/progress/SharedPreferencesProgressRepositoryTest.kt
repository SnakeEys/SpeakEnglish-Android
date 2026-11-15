package com.english.app.data.progress

import com.english.app.domain.model.LessonProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedPreferencesProgressRepositoryTest {

    @Test
    fun get_unknownLesson_returnsNull() {
        val repository = SharedPreferencesProgressRepository(FakeSharedPreferences())

        assertNull(repository.get("lesson_01"))
    }

    @Test
    fun save_thenReadWithNewRepositoryInstance_returnsSavedProgress() {
        val prefs = FakeSharedPreferences()
        val progress = LessonProgress(
            lessonId = "lesson_01",
            lastScorePercent = 67,
            completedAtMillis = 1_700_000_000_000L,
        )

        SharedPreferencesProgressRepository(prefs).save(progress)
        val reloaded = SharedPreferencesProgressRepository(prefs).get("lesson_01")

        assertEquals(progress, reloaded)
    }

    @Test
    fun get_corruptedScoreValue_returnsNull() {
        val prefs = FakeSharedPreferences(
            mapOf("lesson_progress_lesson_01_score" to "not-a-number"),
        )
        val repository = SharedPreferencesProgressRepository(prefs)

        assertNull(repository.get("lesson_01"))
    }
}
