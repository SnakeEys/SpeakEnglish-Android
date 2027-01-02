package com.english.app.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import com.english.app.domain.shadowing.streaming.MicNoiseGate
import com.english.app.domain.shadowing.streaming.RmsDb
import com.english.app.domain.shadowing.streaming.StreamingSessionPlanner
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * 耳机路径的双音轨会话引擎：AudioTrack 播放段落 PCM（16 kHz 立体声）+ AudioRecord 采集
 * 16 kHz 单声道，按 10 ms 帧回调。闭门帧以零帧回调，静默不产生可识别音频。
 *
 * 一个实例 = 一段会话；回调运行在采集线程，调用方自行切回主线程。
 */
class StreamingCaptureEngine(
    private val onFrame: (frame: ShortArray, gateOpen: Boolean) -> Unit,
) : AutoCloseable {

    private val gate = MicNoiseGate()
    private val stopRequested = AtomicBoolean(false)
    private val captureDone = AtomicBoolean(false)
    private val zeroFrame = ShortArray(FRAME_SAMPLES)

    @Volatile
    private var playbackThread: Thread? = null

    @Volatile
    private var captureThread: Thread? = null

    private var track: AudioTrack? = null
    private var record: AudioRecord? = null
    private var started = false

    /**
     * 开始双音轨会话：先播放 [demo]（单声道 16 kHz，内部扩成立体声），采集到 [totalFrames] 帧后结束。
     *
     * @throws IllegalStateException 初始化失败（AudioTrack/AudioRecord 未初始化或无权限）。
     */
    fun start(demo: ShortArray, totalFrames: Int, audioSource: Int) {
        check(!started) { "engine already started" }
        stopRequested.set(false)
        captureDone.set(false)
        gate.reset()

        val minTrackBuffer = AudioTrack.getMinBufferSize(
            StreamingSessionPlanner.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minTrackBuffer <= 0) throw IllegalStateException("audio init failed: track")
        val newTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(StreamingSessionPlanner.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setBufferSizeInBytes(max(minTrackBuffer, MIN_BUFFER_BYTES))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        if (newTrack.state != AudioTrack.STATE_INITIALIZED) {
            newTrack.release()
            throw IllegalStateException("audio init failed: track")
        }

        val minRecordBuffer = AudioRecord.getMinBufferSize(
            StreamingSessionPlanner.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minRecordBuffer <= 0) {
            newTrack.release()
            throw IllegalStateException("audio init failed: record")
        }
        val newRecord = try {
            AudioRecord.Builder()
                .setAudioSource(audioSource)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(StreamingSessionPlanner.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(max(minRecordBuffer, MIN_BUFFER_BYTES))
                .build()
        } catch (e: SecurityException) {
            // 录音权限由调用方检查；权限缺失时以错误态展示而非崩溃。
            newTrack.release()
            throw IllegalStateException("audio init failed: record", e)
        } catch (e: Exception) {
            newTrack.release()
            throw IllegalStateException("audio init failed: record", e)
        }
        if (newRecord.state != AudioRecord.STATE_INITIALIZED) {
            newRecord.release()
            newTrack.release()
            throw IllegalStateException("audio init failed: record")
        }

        track = newTrack
        record = newRecord
        started = true

        newTrack.play()
        newRecord.startRecording()
        Log.i(
            TAG,
            "route source=$audioSource in=${deviceLabel(newRecord.routedDevice)} out=${deviceLabel(newTrack.routedDevice)}",
        )

        val stereoSamples = toStereo(demo)
        playbackThread = Thread({ playbackLoop(newTrack, stereoSamples) }, "shadow-playback")
            .also { it.start() }
        captureThread = Thread({ captureLoop(newRecord, totalFrames) }, "shadow-capture")
            .also { it.start() }
    }

    fun stop() {
        if (!started) return
        stopRequested.set(true)
        captureDone.set(true)
        playbackThread?.let { join(it) }
        captureThread?.let { join(it) }
        playbackThread = null
        captureThread = null
        started = false

        val finalRecord = record
        record = null
        if (finalRecord != null) {
            try {
                finalRecord.stop()
            } catch (_: Exception) {
            }
            finalRecord.release()
        }
        val finalTrack = track
        track = null
        if (finalTrack != null) {
            try {
                finalTrack.stop()
            } catch (_: Exception) {
            }
            finalTrack.release()
        }
    }

    override fun close() = stop()

    private fun deviceLabel(info: android.media.AudioDeviceInfo?): String =
        if (info == null) "none" else "type=${info.type}/name=${info.productName}"

    private fun join(thread: Thread) {
        try {
            thread.join(THREAD_JOIN_TIMEOUT_MS)
        } catch (_: InterruptedException) {
        }
    }

    private fun playbackLoop(track: AudioTrack, demo: ShortArray) {
        val total = demo.size / STEREO_FRAME_SAMPLES
        val silence = ShortArray(STEREO_FRAME_SAMPLES)
        var index = 0
        while (!stopRequested.get() && !captureDone.get()) {
            val frame = if (index < total) {
                val f = ShortArray(STEREO_FRAME_SAMPLES)
                System.arraycopy(demo, index * STEREO_FRAME_SAMPLES, f, 0, STEREO_FRAME_SAMPLES)
                index++
                f
            } else {
                silence
            }
            val written = track.write(frame, 0, STEREO_FRAME_SAMPLES, AudioTrack.WRITE_BLOCKING)
            if (written < 0) break
        }
    }

    private fun captureLoop(record: AudioRecord, totalFrames: Int) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val capture = ShortArray(FRAME_SAMPLES)
        var frameIndex = 0
        while (!stopRequested.get() && frameIndex < totalFrames) {
            val n = record.read(capture, 0, FRAME_SAMPLES)
            if (n < 0) break
            if (n != FRAME_SAMPLES) continue
            val gateOpen = gate.onFrame(RmsDb.of(capture))
            onFrame(if (gateOpen) capture else zeroFrame, gateOpen)
            frameIndex++
        }
        captureDone.set(true)
    }

    private fun toStereo(mono: ShortArray): ShortArray {
        val stereo = ShortArray(mono.size * 2)
        for (i in mono.indices) {
            stereo[i * 2] = mono[i]
            stereo[i * 2 + 1] = mono[i]
        }
        return stereo
    }

    private companion object {
        const val TAG = "StreamingShadow"
        const val FRAME_SAMPLES = StreamingSessionPlanner.FRAME_SAMPLES
        const val STEREO_FRAME_SAMPLES = FRAME_SAMPLES * 2
        const val MIN_BUFFER_BYTES = 6400
        const val THREAD_JOIN_TIMEOUT_MS = 2000L
    }
}
