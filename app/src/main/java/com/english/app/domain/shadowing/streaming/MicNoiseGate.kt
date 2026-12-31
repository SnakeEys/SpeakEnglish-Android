package com.english.app.domain.shadowing.streaming

/**
 * 耳机路径的麦克风语音门：区分人声与环境噪声，闭门帧送 ASR 前置零。
 * 开条件：帧 RMS ≥ max(absMinDb, 自适应底噪 + marginDb)，且连续 [minSpeechFrames] 帧命中；
 * 开门后保持 [holdFrames] 帧。底噪只在闭门帧以 2% 步长向当前电平收敛，范围 [floorMinDb, floorMaxDb]。
 */
class MicNoiseGate(
    private val absMinDb: Double = -40.0,
    private val marginDb: Double = 15.0,
    private val minSpeechFrames: Int = 3,
    private val holdFrames: Int = 40,
    private val floorMinDb: Double = -80.0,
    private val floorMaxDb: Double = -42.0,
) {
    private var noiseFloorDb: Double? = null
    private var candidateFrames = 0
    private var holdRemaining = 0

    fun reset() {
        noiseFloorDb = null
        candidateFrames = 0
        holdRemaining = 0
    }

    fun onFrame(rmsDb: Double): Boolean {
        val floor = noiseFloorDb
        if (floor == null) {
            noiseFloorDb = rmsDb.coerceIn(floorMinDb, floorMaxDb)
            candidateFrames = 0
            holdRemaining = 0
            return false
        }
        val threshold = maxOf(absMinDb, floor + marginDb)
        val candidate = rmsDb >= threshold
        if (candidate) {
            candidateFrames++
        } else {
            candidateFrames = 0
            if (holdRemaining == 0) {
                noiseFloorDb = (floor + (rmsDb - floor) * 0.02).coerceIn(floorMinDb, floorMaxDb)
            }
        }
        if (candidateFrames >= minSpeechFrames) holdRemaining = holdFrames
        if (holdRemaining > 0) {
            holdRemaining--
            return true
        }
        return false
    }
}
