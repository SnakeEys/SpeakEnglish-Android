package com.english.app.ui.shadowing

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.english.app.R
import kotlin.math.max
import kotlin.math.min

/**
 * 录音期间的实时音量波形：固定 [WaveformEnvelope.BAR_COUNT] 根柱，最新电平在中心柱，
 * 越早的电平越靠近两端，因此波形从中间向两侧对称延展且不横向滚动；音量越大中心波峰越高。
 * 非录音状态由调用方隐藏并 [reset]。
 */
class RecordingWaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val levels = FloatArray(WaveformEnvelope.BAR_COUNT)
    private var head = 0

    private val barPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.recording_waveform_bar)
        isAntiAlias = true
    }
    private val barRect = RectF()

    /** 追加一格电平（0..100），覆盖最旧的一格。 */
    fun pushLevel(level: Int) {
        levels[head] = level.coerceIn(0, 100) / 100f
        head = (head + 1) % levels.size
        invalidate()
    }

    /** 清空所有柱（离开录音阶段时调用）。 */
    fun reset() {
        levels.fill(0f)
        head = 0
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        val slot = width.toFloat() / WaveformEnvelope.BAR_COUNT
        val barWidth = slot * BAR_WIDTH_RATIO
        val radius = min(barWidth / 2f, slot / 2f)
        val minHeight = MIN_BAR_HEIGHT_DP * resources.displayMetrics.density
        val centerY = height / 2f
        for (index in levels.indices) {
            val fraction = WaveformEnvelope.fractionFor(levelAt(index), index)
            val barHeight = max(minHeight, height * fraction)
            val left = index * slot + (slot - barWidth) / 2f
            barRect.set(left, centerY - barHeight / 2f, left + barWidth, centerY + barHeight / 2f)
            canvas.drawRoundRect(barRect, radius, radius, barPaint)
        }
    }

    /** 距中心 [WaveformEnvelope.sampleDistance] 个样本的电平：中心柱为最新样本，两侧对称取更早的样本。 */
    private fun levelAt(index: Int): Float {
        val size = levels.size
        val distance = WaveformEnvelope.sampleDistance(index)
        val position = ((head - 1 - distance) % size + size) % size
        return levels[position]
    }

    private companion object {
        const val BAR_WIDTH_RATIO = 0.6f
        const val MIN_BAR_HEIGHT_DP = 2f
    }
}
