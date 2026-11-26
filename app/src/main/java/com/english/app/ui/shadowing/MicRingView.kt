package com.english.app.ui.shadowing

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.english.app.R
import kotlin.math.min

/**
 * 录音状态的光带环：绕麦克风按钮外围画 90° 的渐变弧，由 [startAngle] 驱动旋转。
 * 只做绘制，开始/停止由调用方控制可见性与动画。
 */
class MicRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    var startAngle: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val strokeWidth = STROKE_WIDTH_DP * resources.displayMetrics.density
    private val ringColor = ContextCompat.getColor(context, R.color.recording_ring)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = this@MicRingView.strokeWidth
    }
    private val oval = RectF()
    private var gradient: SweepGradient? = null
    private var gradientSize = 0

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val radius = min(w, h) / 2f - strokeWidth
        val centerX = w / 2f
        val centerY = h / 2f
        oval.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
        if (w != gradientSize) {
            gradient = SweepGradient(centerX, centerY, Color.TRANSPARENT, ringColor)
            gradientSize = w
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (oval.isEmpty) return
        paint.shader = gradient
        canvas.drawArc(oval, startAngle, SWEEP_ANGLE, false, paint)
    }

    private companion object {
        const val STROKE_WIDTH_DP = 3f
        const val SWEEP_ANGLE = 90f
    }
}
