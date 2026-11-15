package com.english.app.data.progress

import android.content.Context
import android.content.SharedPreferences
import com.english.app.domain.model.LessonProgress

class SharedPreferencesProgressRepository(
    private val prefs: SharedPreferences,
) : ProgressRepository {

    override fun get(lessonId: String): LessonProgress? {
        val scoreKey = scoreKey(lessonId)
        if (!prefs.contains(scoreKey)) return null
        return try {
            LessonProgress(
                lessonId = lessonId,
                lastScorePercent = prefs.getInt(scoreKey, 0),
                completedAtMillis = prefs.getLong(completedAtKey(lessonId), 0L),
            )
        } catch (e: ClassCastException) {
            null
        }
    }

    override fun save(progress: LessonProgress) {
        prefs.edit()
            .putInt(scoreKey(progress.lessonId), progress.lastScorePercent)
            .putLong(completedAtKey(progress.lessonId), progress.completedAtMillis)
            .apply()
    }

    private fun scoreKey(lessonId: String) = "${KEY_PREFIX}${lessonId}_score"

    private fun completedAtKey(lessonId: String) = "${KEY_PREFIX}${lessonId}_completed_at"

    companion object {
        private const val PREFS_NAME = "lesson_progress"
        private const val KEY_PREFIX = "lesson_progress_"

        fun create(context: Context): SharedPreferencesProgressRepository {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return SharedPreferencesProgressRepository(prefs)
        }
    }
}
