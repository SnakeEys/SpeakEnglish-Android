package com.english.app.ui.common

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.english.app.R
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** 跟读完成礼花：单个 ValueAnimator 驱动有限粒子，播完回调一次；取消不回调。 */
class ConfettiView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val radius: Float,
        val color: Int,
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val colors = intArrayOf(
        ContextCompat.getColor(context, R.color.pron_band_excellent),
        ContextCompat.getColor(context, R.color.pron_band_good),
        ContextCompat.getColor(context, R.color.pron_band_fair),
        ContextCompat.getColor(context, R.color.pron_band_weak),
        ContextCompat.getColor(context, R.color.pron_band_poor),
        ContextCompat.getColor(context, R.color.brand_secondary),
    )
    private val particles = ArrayList<Particle>(PARTICLE_COUNT)
    private val random = Random(System.nanoTime())
    private var animator: ValueAnimator? = null
    private var progress = 0f

    /** 播放一次；[onEnd] 仅在自然播完后调用，取消/重复播放不会调用。 */
    fun play(durationMs: Long = DURATION_MS, onEnd: () -> Unit = {}) {
        if (animator?.isRunning == true) return
        ensureParticles()
        progress = 0f
        visibility = VISIBLE
        val valueAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs.coerceAtLeast(1L)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) animator = null
                    visibility = GONE
                    if (!cancelled) onEnd()
                }
            })
        }
        animator = valueAnimator
        valueAnimator.start()
    }

    /** 页面离开时立即停止，不触发回调。 */
    fun cancel() {
        animator?.cancel()
        animator = null
        visibility = GONE
    }

    override fun onDetachedFromWindow() {
        cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (particles.isEmpty()) return
        val fade = if (progress <= 0.7f) 1f else (1f - (progress - 0.7f) / 0.3f).coerceIn(0f, 1f)
        for (particle in particles) {
            val x = particle.x + particle.vx * progress * width
            val y = particle.y + particle.vy * progress * height +
                0.5f * GRAVITY * progress * progress * height
            if (y > height.toFloat()) continue
            paint.color = particle.color
            paint.alpha = (fade * 255f).toInt()
            canvas.drawCircle(x, y, particle.radius, paint)
        }
    }

    private fun ensureParticles() {
        if (particles.isNotEmpty()) return
        repeat(PARTICLE_COUNT) {
            val angle = random.nextDouble(0.0, 2 * Math.PI)
            val speed = random.nextDouble(0.15, 0.45).toFloat()
            particles += Particle(
                x = random.nextFloat() * width.coerceAtLeast(1),
                y = -random.nextFloat() * height * 0.1f,
                vx = (cos(angle) * speed).toFloat() * 0.5f,
                vy = random.nextDouble(-0.05, 0.2).toFloat() + (sin(angle) * speed).toFloat() * 0.2f,
                radius = 4f + random.nextFloat() * 6f,
                color = colors[random.nextInt(colors.size)],
            )
        }
    }

    private companion object {
        const val DURATION_MS = 1200L
        const val PARTICLE_COUNT = 120
        const val GRAVITY = 0.35f
    }
}
