package com.english.app.data.player

import android.content.Context

/**
 * 进程级播放器单例。多个页面（详情、跟读、练习）共用同一个实例，
 * 因此页面只能 [AudioPlayer.pause]，不得释放：任何持有该实例的 ViewModel
 * 都依赖它始终可用，释放会让其他页面变成「点什么都没反应」。
 */
object AudioPlayerProvider {
    private var instance: AudioPlayer? = null

    @Synchronized
    fun get(context: Context): AudioPlayer {
        return instance ?: MediaPlayerAudioPlayer(context.applicationContext.assets)
            .also { instance = it }
    }
}
