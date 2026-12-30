package com.ai2sh.hidbt.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/** Turns touches into relative pointer movement, two-finger scrolling and taps. */
class TouchpadView(context: Context, private val listener: Listener) : View(context) {
    interface Listener {
        /** Distances in dp. */
        fun onMove(dx: Float, dy: Float)
        fun onScroll(dy: Float)
        fun onTap()
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val jitter = 2 * density // Smaller movement is held back, so a tap does not shift the pointer.
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var lastX = 0f
    private var lastY = 0f
    private var startX = 0f
    private var startY = 0f
    private var moving = false // Movement is being sent.
    private var moved = false // Too far for a tap.
    private var multiple = false
    private var active = false

    init {
        isClickable = true
        isFocusable = false
        contentDescription = "Touchpad"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(if (active) Color.rgb(34, 37, 42) else Color.rgb(25, 27, 30))
        paint.color = Color.rgb(155, 161, 172)
        paint.textSize = 14f * density
        paint.textAlign = Paint.Align.CENTER
        if (height >= 36 * density) {
            canvas.drawText("Touchpad", width / 2f, height / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                lastX = startX
                lastY = startY
                moving = false
                moved = false
                multiple = false
                active = true
                invalidate()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multiple = true
                moving = true
                moved = true
                lastX = averageX(event)
                lastY = averageY(event)
            }
            MotionEvent.ACTION_MOVE -> {
                val x = averageX(event)
                val y = averageY(event)
                if (abs(x - startX) > slop || abs(y - startY) > slop) moved = true
                if (abs(x - startX) > jitter || abs(y - startY) > jitter) moving = true
                // Until then the last position stays at the start, so held back movement is sent with the first step.
                if (moving) {
                    if (x != lastX || y != lastY) {
                        if (event.pointerCount > 1) listener.onScroll((y - lastY) / density)
                        else listener.onMove((x - lastX) / density, (y - lastY) / density)
                    }
                    lastX = x
                    lastY = y
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val removed = event.actionIndex
                var x = 0f
                var y = 0f
                for (i in 0 until event.pointerCount) if (i != removed) {
                    x += event.getX(i)
                    y += event.getY(i)
                }
                lastX = x / (event.pointerCount - 1)
                lastY = y / (event.pointerCount - 1)
            }
            MotionEvent.ACTION_UP -> {
                if (!moved && !multiple) performClick()
                active = false
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                active = false
                invalidate()
            }
        }
        return true
    }

    private fun averageX(event: MotionEvent): Float {
        var total = 0f
        for (i in 0 until event.pointerCount) total += event.getX(i)
        return total / event.pointerCount
    }
    private fun averageY(event: MotionEvent): Float {
        var total = 0f
        for (i in 0 until event.pointerCount) total += event.getY(i)
        return total / event.pointerCount
    }
    override fun performClick(): Boolean {
        super.performClick()
        listener.onTap()
        return true
    }
}
