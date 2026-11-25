package com.english.app.ui.mine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withClip
import com.english.app.R

/**
 * 本月热度图的单个日期格：日号文本 + 圆角描边 + 可选的双色填充。
 *
 * 同时传入跟读色与完成色时左半（0..width/2）画跟读色、右半画完成色；只传一侧时整格使用该色。
 */
class HeatCellView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {

    private val cornerRadius = CORNER_RADIUS_DP * resources.displayMetrics.density
    private val strokeWidth = STROKE_WIDTH_DP * resources.displayMetrics.density
    private val bounds = RectF()
    private val fillPath = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@HeatCellView.strokeWidth
        color = ContextCompat.getColor(context, R.color.divider_color)
    }
    private val defaultTextColor = currentTextColor
    private var heatColor: Int? = null
    private var completedColor: Int? = null

    fun bind(heatColor: Int?, completedColor: Int?) {
        this.heatColor = heatColor
        this.completedColor = completedColor
        setTextColor(textColorForFill())
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        val inset = strokeWidth / 2f
        bounds.set(inset, inset, width - inset, height - inset)
        fillPath.reset()
        fillPath.addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        drawFill(canvas)
        canvas.drawPath(fillPath, strokePaint)
        super.onDraw(canvas)
    }

    private fun drawFill(canvas: Canvas) {
        val heat = heatColor
        val completed = completedColor
        if (heat == null && completed == null) return
        canvas.withClip(fillPath) {
            if (heat != null && completed != null) {
                fillPaint.color = heat
                drawRect(0f, 0f, width / 2f, height.toFloat(), fillPaint)
                fillPaint.color = completed
                drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), fillPaint)
            } else {
                fillPaint.color = heat ?: checkNotNull(completed)
                drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)
            }
        }
    }

    /** 有填充时按最差对比度在白/黑中选日号颜色，保证深色档位上的文字可读。 */
    private fun textColorForFill(): Int {
        val fills = listOfNotNull(heatColor, completedColor)
        if (fills.isEmpty()) return defaultTextColor
        val whiteContrast = fills.minOf { ColorUtils.calculateContrast(Color.WHITE, it) }
        val blackContrast = fills.minOf { ColorUtils.calculateContrast(Color.BLACK, it) }
        return if (whiteContrast >= blackContrast) Color.WHITE else Color.BLACK
    }

    private companion object {
        const val CORNER_RADIUS_DP = 4f
        const val STROKE_WIDTH_DP = 1f
    }
}
