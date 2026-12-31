package com.english.app.data.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.english.app.domain.pronunciation.PolyphaseResampler
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** 把音频文件整段解码为 16 kHz 单声道 PCM16，供声学播放与流式识别共用。 */
object AudioPcmDecoder {

    fun decodeFile(path: String): ShortArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(path)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) error("no audio track")
            extractor.selectTrack(trackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: error("no mime")
            val inputRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val inputChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcmBytes = ByteArrayOutputStream()
            val bufferInfo = MediaCodec.BufferInfo()
            val copyBuffer = ByteArray(64 * 1024)
            var inputDone = false
            var outputDone = false
            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex) ?: error("input buffer null")
                        val size = extractor.readSampleData(inBuf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                when (val outIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)) {
                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                    MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                    else -> {
                        if (outIndex >= 0) {
                            if (bufferInfo.size > 0) {
                                val outBuf = codec.getOutputBuffer(outIndex) ?: error("output buffer null")
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                var remaining = bufferInfo.size
                                while (remaining > 0) {
                                    val n = minOf(remaining, copyBuffer.size)
                                    outBuf.get(copyBuffer, 0, n)
                                    pcmBytes.write(copyBuffer, 0, n)
                                    remaining -= n
                                }
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }

            val raw = pcmBytes.toByteArray()
            val sampleCount = raw.size / 2
            require(sampleCount > 0) { "decoded pcm is empty" }
            val samples = ShortArray(sampleCount)
            ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

            val frames = sampleCount / inputChannels
            val mono = FloatArray(frames)
            if (inputChannels == 1) {
                for (i in 0 until frames) mono[i] = samples[i].toFloat()
            } else {
                val scale = 1f / inputChannels
                for (i in 0 until frames) {
                    var sum = 0f
                    val base = i * inputChannels
                    for (c in 0 until inputChannels) sum += samples[base + c]
                    mono[i] = sum * scale
                }
            }

            val resampled = PolyphaseResampler.resample(mono, inputRate, TARGET_RATE)
            return ShortArray(resampled.size) { i ->
                resampled[i].roundToInt().coerceIn(-32767, 32767).toShort()
            }
        } catch (e: Exception) {
            throw IllegalStateException("decode failed: $path", e)
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            extractor.release()
        }
    }

    private const val TARGET_RATE = 16_000
    private const val TIMEOUT_US = 10_000L
}
