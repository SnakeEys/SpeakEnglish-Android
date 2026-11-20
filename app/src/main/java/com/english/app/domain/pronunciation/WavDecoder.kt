package com.english.app.domain.pronunciation

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 解码后的单声道音频。[sampleRate] 为原始采样率（未重采样）。 */
data class DecodedAudio(val samples: FloatArray, val sampleRate: Int)

/** RIFF/WAVE 结构不合法（非 PCM16、缺 data、chunk 越界等）。 */
class WavFormatException(message: String) : Exception(message)

/**
 * 最小 WAV 解码器：按 chunk 遍历（真实录音常带 `JUNK`/`LIST` 等前置块，
 * 不能假设 `data` 固定在偏移 44），多声道取算术平均。
 *
 * 只支持 PCM 16 bit；评测链路只需要这一种格式。
 */
object WavDecoder {

    const val TARGET_RATE = 16000

    fun decode(file: File): DecodedAudio = decode(file.readBytes())

    fun decode(bytes: ByteArray): DecodedAudio {
        val fmt = readChunks(bytes)
        val samples = downmix(bytes, fmt)
        return DecodedAudio(samples, fmt.sampleRate)
    }

    /** 解码并重采样到 16 kHz 单声道（评测统一输入格式）。 */
    fun decodeAs16k(file: File): FloatArray = decodeAs16k(file.readBytes())

    fun decodeAs16k(bytes: ByteArray): FloatArray {
        val decoded = decode(bytes)
        return if (decoded.sampleRate == TARGET_RATE) {
            decoded.samples
        } else {
            PolyphaseResampler.resample(decoded.samples, decoded.sampleRate, TARGET_RATE)
        }
    }

    private class Fmt(
        val channels: Int,
        val sampleRate: Int,
        val blockAlign: Int,
        val dataOffset: Int,
        val dataSize: Int,
    )

    private fun readChunks(bytes: ByteArray): Fmt {
        if (bytes.size < 12) throw WavFormatException("文件过短，不是 WAV")
        if (ascii(bytes, 0) != "RIFF" || ascii(bytes, 8) != "WAVE") {
            throw WavFormatException("不是 RIFF/WAVE 文件")
        }
        var channels = 0
        var sampleRate = 0
        var bits = 0
        var blockAlign = 0
        var formatTag = -1
        var fmtSize = 0
        var dataOffset = -1
        var dataSize = 0

        var pos = 12
        while (pos + 8 <= bytes.size) {
            val id = ascii(bytes, pos)
            val size = le32(bytes, pos + 4)
            val body = pos + 8
            if (size < 0 || body.toLong() + size > bytes.size) {
                throw WavFormatException("chunk $id 长度越界: $size")
            }
            when (id) {
                "fmt " -> {
                    if (size < 16) throw WavFormatException("fmt chunk 过短: $size")
                    formatTag = le16(bytes, body)
                    channels = le16(bytes, body + 2)
                    sampleRate = le32(bytes, body + 4)
                    blockAlign = le16(bytes, body + 12)
                    bits = le16(bytes, body + 14)
                    fmtSize = size
                    if (formatTag == 0xFFFE && size >= 40) {
                        // WAVE_FORMAT_EXTENSIBLE: 真实格式在子格式 GUID 的前两字节
                        formatTag = le16(bytes, body + 24)
                    }
                }
                "data" -> {
                    dataOffset = body
                    dataSize = size
                }
            }
            if (dataOffset >= 0 && fmtSize > 0) break
            pos = body + size + (size and 1)
        }

        if (fmtSize == 0) throw WavFormatException("缺少 fmt chunk")
        if (formatTag != 1) throw WavFormatException("仅支持 PCM 格式，实际: 0x${formatTag.toString(16)}")
        if (bits != 16) throw WavFormatException("仅支持 16 bit 采样，实际: $bits")
        if (channels <= 0) throw WavFormatException("声道数非法: $channels")
        if (sampleRate <= 0) throw WavFormatException("采样率非法: $sampleRate")
        if (blockAlign != channels * 2) throw WavFormatException("blockAlign 非法: $blockAlign")
        if (dataOffset < 0) throw WavFormatException("缺少 data chunk")
        if (dataSize <= 0) throw WavFormatException("data chunk 为空")
        return Fmt(channels, sampleRate, blockAlign, dataOffset, dataSize)
    }

    private fun downmix(bytes: ByteArray, fmt: Fmt): FloatArray {
        val frames = fmt.dataSize / fmt.blockAlign
        if (frames <= 0) throw WavFormatException("data chunk 为空")
        val out = FloatArray(frames)
        var offset = fmt.dataOffset
        for (i in 0 until frames) {
            var sum = 0
            for (c in 0 until fmt.channels) {
                val lo = bytes[offset].toInt() and 0xFF
                val hi = bytes[offset + 1].toInt()
                sum += (hi shl 8) or lo
                offset += 2
            }
            out[i] = (sum.toDouble() / fmt.channels / 32768.0).toFloat()
        }
        return out
    }

    private fun ascii(bytes: ByteArray, offset: Int): String =
        String(bytes, offset, 4, Charsets.US_ASCII)

    private fun le16(bytes: ByteArray, offset: Int): Int =
        ByteBuffer.wrap(bytes, offset, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF

    private fun le32(bytes: ByteArray, offset: Int): Int =
        ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
}
