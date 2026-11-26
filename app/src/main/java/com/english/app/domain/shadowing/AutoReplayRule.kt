package com.english.app.domain.shadowing

/** 自动回放判定：开关默认开；同一条录音只自动播放一次。 */
object AutoReplayRule {

    fun isEnabled(raw: Boolean?): Boolean = raw ?: true

    fun shouldAutoReplay(enabled: Boolean, currentKey: String?, lastPlayedKey: String?): Boolean =
        enabled && currentKey != null && currentKey != lastPlayedKey
}
