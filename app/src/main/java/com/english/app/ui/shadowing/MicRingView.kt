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
import androidx.core.graphics.withRotation
import com.english.app.R
import kotlin.math.min

/**
 * 录音状态的整环光带：绕麦克风按钮外围画 360° 渐变圆环，由 [startAngle] 驱动渐变旋转。
 * 环半径取 `min(w, h) / 2 - strokeWidth`，使描边内缘压住按钮外缘，视觉上完全贴合无间距。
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
    private val edgeColor = Color.argb(
        (EDGE_ALPHA * ALPHA_MAX).toInt(),
        Color.red(ringColor),
        Color.green(ringColor),
        Color.blue(ringColor),
    )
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
            // 两端同透明度，360° 接缝连续；整环处处可见，不再是单段 90° 光带。
            gradient = SweepGradient(
                centerX,
                centerY,
                intArrayOf(edgeColor, ringColor, edgeColor),
                floatArrayOf(0f, 0.5f, 1f),
            )
            gradientSize = w
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (oval.isEmpty) return
        paint.shader = gradient
        // 整环几何旋转不变，旋转的是渐变方向：等效于 2.5.8 的光带绕行观感。
        canvas.withRotation(startAngle, width / 2f, height / 2f) {
            drawArc(oval, 0f, SWEEP_ANGLE, false, paint)
        }
    }

    private companion object {
        const val STROKE_WIDTH_DP = 3f
        const val SWEEP_ANGLE = 360f
        const val EDGE_ALPHA = 0.25f
        const val ALPHA_MAX = 255f
    }
}
