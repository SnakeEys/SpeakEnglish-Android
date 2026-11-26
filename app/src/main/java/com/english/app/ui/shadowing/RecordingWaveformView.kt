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

/**
 * 录音期间的实时音量波形：固定 48 根柱，环形缓冲保存最近电平；非录音状态由调用方隐藏并 [reset]。
 */
class RecordingWaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val levels = FloatArray(BAR_COUNT)
    private var head = 0

    private val barPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.recording_waveform_bar)
        isAntiAlias = true
    }
    private val barRect = RectF()

    /** 追加一格电平（0..100），最旧的柱被覆盖。 */
    fun pushLevel(level: Int) {
        levels[head] = level.coerceIn(0, 100) / 100f
        head = (head + 1) % BAR_COUNT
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
        val barWidth = width / (BAR_COUNT * 1.5f)
        val gap = barWidth * 0.5f
        val minHeight = MIN_BAR_HEIGHT_DP * resources.displayMetrics.density
        val centerY = height / 2f
        for (index in levels.indices) {
            // 环形缓冲最旧的一格在 head，绘制时左起为最旧 → 最新，波形自然右移。
            val level = levels[(head + index) % BAR_COUNT]
            val barHeight = max(minHeight, height * level)
            val left = index * (barWidth + gap)
            barRect.set(left, centerY - barHeight / 2f, left + barWidth, centerY + barHeight / 2f)
            val radius = barWidth / 2f
            canvas.drawRoundRect(barRect, radius, radius, barPaint)
        }
    }

    private companion object {
        const val BAR_COUNT = 48
        const val MIN_BAR_HEIGHT_DP = 2f
    }
}
