package com.example.snow

import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.example.data.SnowConfig

/**
 * Lightweight, non-touchable hardware-accelerated View attached to WindowManager
 * to render falling snow and the accumulating bottom snowbank across the screen.
 */
class SnowOverlayView(
    context: Context,
    onDepthChanged: (Int) -> Unit
) : View(context) {

    val simulation = SnowSimulation(
        density = context.resources.displayMetrics.density,
        maxFlakeCapacity = 165,
        isPreviewMode = false
    ).apply {
        this.onDepthChanged = onDepthChanged
    }

    private var lastFrameNanos = 0L
    private var isRunning = false
    private var isScreenInteractive = true

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!isRunning || !isScreenInteractive || visibility != VISIBLE) return
            val now = System.nanoTime()
            val dt = if (lastFrameNanos == 0L) {
                0.016f
            } else {
                ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
            }
            lastFrameNanos = now
            simulation.step(dt)
            invalidate()
            postOnAnimation(this)
        }
    }

    init {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
        setWillNotDraw(false)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun updateConfig(config: SnowConfig) {
        simulation.updateConfig(config)
    }

    fun setTiltX(tiltX: Float) {
        simulation.setTiltX(tiltX)
    }

    fun clearSnow() {
        simulation.clearSnow()
    }

    fun triggerGust() {
        simulation.triggerGust()
    }

    fun setScreenInteractive(interactive: Boolean) {
        isScreenInteractive = interactive
        if (interactive && isRunning) {
            lastFrameNanos = 0L
            removeCallbacks(frameRunnable)
            postOnAnimation(frameRunnable)
        } else {
            removeCallbacks(frameRunnable)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        simulation.setSize(w.toFloat(), h.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        simulation.draw(canvas)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isRunning = true
        lastFrameNanos = 0L
        postOnAnimation(frameRunnable)
    }

    override fun onDetachedFromWindow() {
        isRunning = false
        removeCallbacks(frameRunnable)
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && isRunning && isScreenInteractive) {
            lastFrameNanos = 0L
            removeCallbacks(frameRunnable)
            postOnAnimation(frameRunnable)
        } else {
            removeCallbacks(frameRunnable)
        }
    }
}
