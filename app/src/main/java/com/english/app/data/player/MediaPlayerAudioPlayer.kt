package com.english.app.data.player

import android.content.res.AssetManager
import android.media.MediaPlayer
import com.english.app.data.net.RemoteUrl
import com.english.app.domain.model.MediaSource
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException

class MediaPlayerAudioPlayer(private val assets: AssetManager) : AudioPlayer {

    private val player = MediaPlayer()
    private val machine = PlayerStateMachine()
    private var activeSource: MediaSource? = null

    override val state: StateFlow<PlaybackState> = machine.state

    override fun prepare(source: MediaSource) {
        player.reset()
        machine.prepare()
        activeSource = source
        player.setOnPreparedListener { machine.prepared(it.duration.toLong()) }
        player.setOnCompletionListener { machine.completed() }
        player.setOnErrorListener { _, what, extra ->
            val remote = activeSource as? MediaSource.Remote
            if (remote != null) {
                machine.fail(PlayerError.RemoteFailed(remote.url))
            } else {
                machine.fail(PlayerError.PlaybackFailed(what, extra))
            }
            true
        }

        when (source) {
            is MediaSource.Asset -> {
                val assetPath = source.path
                try {
                    assets.openFd(assetPath).use { descriptor ->
                        player.setDataSource(
                            descriptor.fileDescriptor,
                            descriptor.startOffset,
                            descriptor.length,
                        )
                    }
                    player.prepareAsync()
                } catch (e: IOException) {
                    machine.fail(PlayerError.AssetMissing(assetPath))
                }
            }
            is MediaSource.LocalFile -> {
                try {
                    player.setDataSource(source.path)
                    player.prepareAsync()
                } catch (e: IOException) {
                    machine.fail(PlayerError.FileMissing(source.path))
                }
            }
            is MediaSource.Remote -> {
                try {
                    player.setDataSource(RemoteUrl.encoded(source.url))
                    player.prepareAsync()
                } catch (e: IOException) {
                    machine.fail(PlayerError.RemoteFailed(source.url))
                }
            }
        }
    }

    override fun play() {
        if (state.value.status == PlaybackStatus.PLAYING) return
        if (state.value.status == PlaybackStatus.COMPLETED) {
            player.seekTo(0)
        }
        if (machine.play()) {
            player.start()
        }
    }

    override fun pause() {
        if (state.value.status != PlaybackStatus.PLAYING) return
        player.pause()
        machine.pause(player.currentPosition.toLong())
    }

    override fun seekTo(positionMs: Long) {
        val duration = state.value.durationMs
        val clamped = positionMs.coerceIn(0L, duration)
        player.seekTo(clamped.toInt())
        machine.updatePosition(clamped)
    }

    override fun currentPositionMs(): Long =
        try {
            player.currentPosition.toLong()
        } catch (e: IllegalStateException) {
            0L
        }

    override fun release() {
        player.release()
        machine.released()
    }
}
