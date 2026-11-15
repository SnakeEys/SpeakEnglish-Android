package com.english.app.data.player

import android.content.Context

object AudioPlayerProvider {
    private var instance: AudioPlayer? = null

    @Synchronized
    fun get(context: Context): AudioPlayer {
        return instance ?: MediaPlayerAudioPlayer(context.applicationContext.assets)
            .also { instance = it }
    }

    @Synchronized
    fun release() {
        instance?.release()
        instance = null
    }
}
