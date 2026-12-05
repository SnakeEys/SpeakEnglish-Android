package com.english.app.data.recorder

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile

/**
 * 16 kHz 单声道 PCM16 录音，写入标准 WAV；结束后按峰值做增益归一化，提升回放音量。
 */
class AudioRecordVoiceRecorder : VoiceRecorder {

    @Volatile
    private var running = false

    private var audioRecord: AudioRecord? = null
    private var outputFile: File? = null
    private var scope: CoroutineScope? = null
    private var captureJob: Job? = null
    private var samplesWritten = 0L

    private val mutableAmplitude = MutableStateFlow(0)
    private val mutableLevels = MutableSharedFlow<Int>(extraBufferCapacity = 64)

    override val isRecording: Boolean
        get() = running

    override val amplitude: StateFlow<Int> = mutableAmplitude.asStateFlow()

    /** 每个音频缓冲一帧，重复电平不折叠（静音检测按帧计时依赖此流）。 */
    override val levels: Flow<Int> = mutableLevels.asSharedFlow()

    /**
     * 调用方必须已获得 RECORD_AUDIO：UI 在进入前检查并请求权限。
     * 这里仍捕获 SecurityException 兜底（权限可能在检查与被撤销之间变化）。
     */
    @SuppressLint("MissingPermission")
    override fun start(outputFile: File): Boolean {
        if (running) return false

        val minBufferBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferBytes = if (minBufferBytes > 0) {
            maxOf(minBufferBytes, MIN_BUFFER_BYTES)
        } else {
            MIN_BUFFER_BYTES
        }
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        } catch (e: IllegalArgumentException) {
            return false
        } catch (e: SecurityException) {
            return false
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }

        outputFile.parentFile?.mkdirs()
        try {
            FileOutputStream(outputFile).use { stream ->
                stream.write(WavWriter.header(0, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE))
            }
            record.startRecording()
        } catch (e: IOException) {
            record.release()
            return false
        } catch (e: IllegalStateException) {
            record.release()
            return false
        } catch (e: SecurityException) {
            record.release()
            return false
        }
        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            record.release()
            return false
        }

        this.audioRecord = record
        this.outputFile = outputFile
        samplesWritten = 0L
        running = true

        val captureScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope = captureScope
        captureJob = captureScope.launch { capture(record, outputFile) }
        return true
    }

    override fun stop(): RecordingResult? {
        if (!running) return null
        running = false
        mutableAmplitude.value = 0

        val record = audioRecord
        audioRecord = null
        try {
            record?.stop()
        } catch (e: IllegalStateException) {
            // 已停止或未初始化；继续释放。
        }
        record?.release()
        awaitCapture()

        val file = outputFile
        outputFile = null
        val samples = samplesWritten
        samplesWritten = 0L
        if (file == null) return null

        if (samples <= 0L) {
            file.delete()
            return null
        }
        val dataBytes = (samples * BYTES_PER_SAMPLE).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val normalizedPeak = try {
            val peak = normalize(file, dataBytes)
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0L)
                raf.write(WavWriter.header(dataBytes, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE))
            }
            peak
        } catch (e: IOException) {
            file.delete()
            return null
        }
        return RecordingResult(
            file = file,
            durationMs = samples * 1000L / SAMPLE_RATE,
            peakAmplitude = normalizedPeak,
        )
    }

    override fun cancel() {
        running = false
        mutableAmplitude.value = 0
        val record = audioRecord
        audioRecord = null
        try {
            record?.stop()
        } catch (e: IllegalStateException) {
            // 已停止或未初始化；继续释放。
        }
        record?.release()
        awaitCapture()
        outputFile?.delete()
        outputFile = null
        samplesWritten = 0L
    }

    private fun awaitCapture() {
        val job = captureJob
        captureJob = null
        if (job != null) {
            runBlocking { withTimeoutOrNull(CAPTURE_JOIN_TIMEOUT_MS) { job.join() } }
        }
        scope?.cancel()
        scope = null
    }

    private fun capture(record: AudioRecord, file: File) {
        val buffer = ShortArray(BUFFER_SAMPLES)
        val sink = try {
            RandomAccessFile(file, "rw").apply { seek(WavWriter.HEADER_SIZE.toLong()) }
        } catch (e: IOException) {
            return
        }
        try {
            while (running) {
                val read = record.read(buffer, 0, buffer.size)
                if (read < 0) break
                if (read == 0) continue
                val bytes = ByteArray(read * BYTES_PER_SAMPLE)
                for (index in 0 until read) {
                    val sample = buffer[index].toInt()
                    bytes[index * 2] = (sample and BYTE_MASK).toByte()
                    bytes[index * 2 + 1] = ((sample shr 8) and BYTE_MASK).toByte()
                }
                sink.write(bytes)
                var sumSquares = 0.0
                for (index in 0 until read) {
                    val value = buffer[index].toInt()
                    sumSquares += (value.toDouble() * value)
                }
                val rms = kotlin.math.sqrt(sumSquares / read)
                val level = (rms * 100 / MAX_SAMPLE_VALUE).toInt().coerceIn(0, 100)
                mutableAmplitude.value = level
                mutableLevels.tryEmit(level)
                samplesWritten += read
            }
        } catch (e: IOException) {
            // 存储不可写：保留已写入部分，stop() 会按实际样本数收尾。
        } finally {
            try {
                sink.close()
            } catch (e: IOException) {
                // 关闭失败不影响已写入的数据。
            }
        }
    }

    /** 读回已写入的 PCM 数据做峰值归一化并写回，返回归一化后的峰值。 */
    private fun normalize(file: File, dataBytes: Int): Int {
        val samples = ShortArray(dataBytes / BYTES_PER_SAMPLE)
        val bytes = ByteArray(dataBytes)
        var normalizedPeak = 0
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(WavWriter.HEADER_SIZE.toLong())
            raf.readFully(bytes)
            for (index in samples.indices) {
                samples[index] = (
                    (bytes[index * 2].toInt() and BYTE_MASK) or
                        ((bytes[index * 2 + 1].toInt() and BYTE_MASK) shl 8)
                    ).toShort()
            }
            val amplified = PcmNormalizer.amplify(
                samples,
                PcmNormalizer.gainFor(PcmNormalizer.peakOf(samples)),
            )
            val out = ByteArray(dataBytes)
            for (index in amplified.indices) {
                val value = amplified[index].toInt()
                out[index * 2] = (value and BYTE_MASK).toByte()
                out[index * 2 + 1] = ((value shr 8) and BYTE_MASK).toByte()
            }
            raf.seek(WavWriter.HEADER_SIZE.toLong())
            raf.write(out)
            normalizedPeak = PcmNormalizer.peakOf(amplified)
        }
        return normalizedPeak
    }

    private companion object {
        const val SAMPLE_RATE = 16000
        const val CHANNELS = 1
        const val BITS_PER_SAMPLE = 16
        const val BYTES_PER_SAMPLE = 2
        const val BUFFER_SAMPLES = 3200
        const val MIN_BUFFER_BYTES = 6400
        const val CAPTURE_JOIN_TIMEOUT_MS = 2000L
        const val BYTE_MASK = 0xFF
        const val MAX_SAMPLE_VALUE = 32768
    }
}
