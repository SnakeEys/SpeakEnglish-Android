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
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.math.abs

/**
 * 16 kHz 单声道 PCM16 录音，写入标准 WAV；峰值幅度用于判断录音是否有效。
 */
class AudioRecordVoiceRecorder : VoiceRecorder {

    @Volatile
    private var running = false

    private var audioRecord: AudioRecord? = null
    private var outputFile: File? = null
    private var scope: CoroutineScope? = null
    private var captureJob: Job? = null
    private var samplesWritten = 0L

    @Volatile
    private var peakAmplitude = 0

    override val isRecording: Boolean
        get() = running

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
        peakAmplitude = 0
        running = true

        val captureScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope = captureScope
        captureJob = captureScope.launch { capture(record, outputFile) }
        return true
    }

    override fun stop(): RecordingResult? {
        if (!running) return null
        running = false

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
        val peak = peakAmplitude
        peakAmplitude = 0
        if (file == null) return null

        if (samples <= 0L) {
            file.delete()
            return null
        }
        val dataBytes = (samples * BYTES_PER_SAMPLE).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        try {
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0L)
                raf.write(WavWriter.header(dataBytes, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE))
            }
        } catch (e: IOException) {
            file.delete()
            return null
        }
        return RecordingResult(
            file = file,
            durationMs = samples * 1000L / SAMPLE_RATE,
            peakAmplitude = peak,
        )
    }

    override fun cancel() {
        running = false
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
        peakAmplitude = 0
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
                var localPeak = peakAmplitude
                for (index in 0 until read) {
                    val sample = buffer[index].toInt()
                    val magnitude = abs(sample).coerceAtMost(Short.MAX_VALUE.toInt())
                    if (magnitude > localPeak) localPeak = magnitude
                    bytes[index * 2] = (sample and BYTE_MASK).toByte()
                    bytes[index * 2 + 1] = ((sample shr 8) and BYTE_MASK).toByte()
                }
                sink.write(bytes)
                peakAmplitude = localPeak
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

    private companion object {
        const val SAMPLE_RATE = 16000
        const val CHANNELS = 1
        const val BITS_PER_SAMPLE = 16
        const val BYTES_PER_SAMPLE = 2
        const val BUFFER_SAMPLES = 3200
        const val MIN_BUFFER_BYTES = 6400
        const val CAPTURE_JOIN_TIMEOUT_MS = 2000L
        const val BYTE_MASK = 0xFF
    }
}
