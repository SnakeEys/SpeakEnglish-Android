package com.english.app.data.recorder

/** 生成标准 RIFF/WAVE PCM 头；录音过程中先写 0 字节数据长度，结束时回写真实长度。 */
object WavWriter {
    const val HEADER_SIZE = 44

    fun header(dataBytes: Int, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val blockAlign = channels * bitsPerSample / BITS_PER_BYTE
        val byteRate = sampleRate * blockAlign
        val header = ByteArray(HEADER_SIZE)
        header.putAscii(0, "RIFF")
        header.putIntLe(4, RIFF_CHUNK_SIZE + dataBytes)
        header.putAscii(8, "WAVE")
        header.putAscii(12, "fmt ")
        header.putIntLe(16, PCM_FMT_CHUNK_SIZE)
        header.putShortLe(20, PCM_FORMAT)
        header.putShortLe(22, channels)
        header.putIntLe(24, sampleRate)
        header.putIntLe(28, byteRate)
        header.putShortLe(32, blockAlign)
        header.putShortLe(34, bitsPerSample)
        header.putAscii(36, "data")
        header.putIntLe(40, dataBytes)
        return header
    }

    private fun ByteArray.putAscii(offset: Int, value: String) {
        value.forEachIndexed { index, char -> this[offset + index] = char.code.toByte() }
    }

    private fun ByteArray.putIntLe(offset: Int, value: Int) {
        for (index in 0 until 4) {
            this[offset + index] = ((value shr (8 * index)) and BYTE_MASK).toByte()
        }
    }

    private fun ByteArray.putShortLe(offset: Int, value: Int) {
        for (index in 0 until 2) {
            this[offset + index] = ((value shr (8 * index)) and BYTE_MASK).toByte()
        }
    }

    private const val RIFF_CHUNK_SIZE = 36
    private const val PCM_FMT_CHUNK_SIZE = 16
    private const val PCM_FORMAT = 1
    private const val BITS_PER_BYTE = 8
    private const val BYTE_MASK = 0xFF
}
