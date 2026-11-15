package com.english.app.ui.common

import com.english.app.R
import com.english.app.data.player.PlayerError

/** 把播放器错误映射为用户可读的文案资源，供听力练习与跟读共用。 */
fun PlayerError.messageRes(): Int = when (this) {
    is PlayerError.AssetMissing, is PlayerError.FileMissing -> R.string.playback_error_missing
    is PlayerError.UnsupportedSource -> R.string.playback_error_remote
    is PlayerError.RemoteFailed -> R.string.playback_error_network
    is PlayerError.PlaybackFailed -> R.string.playback_error_failed
}
