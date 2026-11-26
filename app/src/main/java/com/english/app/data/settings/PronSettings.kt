package com.english.app.data.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * 跟读发音评分的本地开关。两个键同属一个 SharedPreferences 文件：
 * 是否评分、是否已经问过用户（问过就永不再主动弹）。
 *
 * 默认关闭：评分是实验性能力，未明确同意前不消耗 CPU/电量。
 */
class PronSettings(private val prefs: SharedPreferences) {

    val scoringEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCORING_ENABLED, false)

    val promptAnswered: Boolean
        get() = prefs.getBoolean(KEY_PROMPT_ANSWERED, false)

    fun setScoringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCORING_ENABLED, enabled).apply()
    }

    fun setPromptAnswered() {
        prefs.edit().putBoolean(KEY_PROMPT_ANSWERED, true).apply()
    }

    /** 录音结束后是否自动回放；默认开。 */
    val autoReplayEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_REPLAY_ENABLED, true)

    fun setAutoReplayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_REPLAY_ENABLED, enabled).apply()
    }

    companion object {
        const val PREFS_NAME = "pronunciation_settings"
        const val KEY_SCORING_ENABLED = "scoring_enabled"
        const val KEY_PROMPT_ANSWERED = "prompt_answered"
        const val KEY_AUTO_REPLAY_ENABLED = "auto_replay_enabled"

        fun create(context: Context): PronSettings =
            PronSettings(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}
