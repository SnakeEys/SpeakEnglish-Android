package com.english.app.data.settings

import android.content.Context
import android.content.SharedPreferences

/** 详情页「跟读」按钮的入口偏好：每次询问 / 直接精听跟读 / 直接影子跟读（耳机）。 */
enum class FollowEntryMode(val stored: String) {
    ASK("ASK"),
    INTENSIVE("INTENSIVE"),
    STREAMING("STREAMING"),
}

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

    /** 示范音频播完后自动开始录音；默认开。 */
    val autoRecordEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECORD_ENABLED, true)

    fun setAutoRecordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RECORD_ENABLED, enabled).apply()
    }

    /** 自动录音权限是否已提示过（拒绝后只提示一次，不再反复弹窗）。 */
    val autoRecordPermissionPrompted: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECORD_PERMISSION_PROMPTED, false)

    fun setAutoRecordPermissionPrompted() {
        prefs.edit().putBoolean(KEY_AUTO_RECORD_PERMISSION_PROMPTED, true).apply()
    }

    /** 跟读入口偏好；未知或缺失值回落「每次询问」。 */
    val followEntryMode: FollowEntryMode
        get() = when (prefs.getString(KEY_FOLLOW_ENTRY_MODE, null)) {
            FollowEntryMode.INTENSIVE.stored -> FollowEntryMode.INTENSIVE
            FollowEntryMode.STREAMING.stored -> FollowEntryMode.STREAMING
            else -> FollowEntryMode.ASK
        }

    fun setFollowEntryMode(mode: FollowEntryMode) {
        prefs.edit().putString(KEY_FOLLOW_ENTRY_MODE, mode.stored).apply()
    }

    companion object {
        const val PREFS_NAME = "pronunciation_settings"
        const val KEY_SCORING_ENABLED = "scoring_enabled"
        const val KEY_PROMPT_ANSWERED = "prompt_answered"
        const val KEY_AUTO_REPLAY_ENABLED = "auto_replay_enabled"
        const val KEY_AUTO_RECORD_ENABLED = "auto_record_enabled"
        const val KEY_AUTO_RECORD_PERMISSION_PROMPTED = "auto_record_permission_prompted"
        const val KEY_FOLLOW_ENTRY_MODE = "follow_entry_mode"

        fun create(context: Context): PronSettings =
            PronSettings(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}
