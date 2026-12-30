package com.ai2sh.hidbt.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.SparseIntArray
import android.view.MotionEvent
import android.view.View

/** Visual-only input surface for the initialization milestone. No HID reports are sent. */
class KeyboardPreviewView(context: Context) : View(context) {
    private data class Key(val label: String, val weight: Float = 1f)
    private data class Cell(val key: Key, val bounds: RectF)
    private fun row(vararg labels: String) = labels.map { Key(it) }
    private val rows = listOf(
        row("Esc", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12"),
        row("1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=") + Key("Back", 2f),
        listOf(Key("Tab", 1.5f)) + row("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "[", "]"),
        listOf(Key("Caps", 1.6f)) + row("A", "S", "D", "F", "G", "H", "J", "K", "L", ";", "'") + Key("Enter", 1.8f),
        listOf(Key("Shift", 2f)) + row("Z", "X", "C", "V", "B", "N", "M", ",", ".", "/") + Key("Shift", 2f),
        listOf(Key("Ctrl", 1.5f), Key("Alt", 1.5f), Key("Super", 1.5f), Key("Space", 5f)) + row("←", "↑", "↓", "→")
    )
    private val cells = mutableListOf<Cell>()
    private val pointers = SparseIntArray()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private var header = 0f

    init {
        contentDescription = "HIDBT keyboard preview. Bluetooth is not connected."
        isClickable = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        pointers.clear()
        cells.clear()
        val gap = 4f * density
        val side = 12f * density
        header = 32f * density
        val rowHeight = ((h - header - gap * (rows.size + 1)) / rows.size).coerceAtLeast(1f)
        rows.forEachIndexed { index, row ->
            val available = (w - side * 2 - gap * (row.size - 1)).coerceAtLeast(1f)
            val unit = available / row.sumOf { it.weight.toDouble() }.toFloat()
            var x = side
            val y = header + gap + index * (rowHeight + gap)
            row.forEach { key ->
                val right = x + unit * key.weight
                cells.add(Cell(key, RectF(x, y, right, y + rowHeight)))
                x = right + gap
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(16, 17, 19))
        paint.color = Color.LTGRAY
        paint.textSize = 12f * density
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("HIDBT  •  UI preview  •  Bluetooth not connected", 12f * density, header * 0.65f, paint)
        paint.textAlign = Paint.Align.CENTER
        for (i in cells.indices) {
            val cell = cells[i]
            var pressed = false
            for (j in 0 until pointers.size()) if (pointers.valueAt(j) == i) pressed = true
            paint.color = if (pressed) Color.rgb(54, 105, 180) else Color.rgb(45, 48, 53)
            canvas.drawRoundRect(cell.bounds, 5f * density, 5f * density, paint)
            paint.color = Color.WHITE
            paint.textSize = minOf(15f * density, cell.bounds.height() * 0.45f)
            if (paint.measureText(cell.key.label) > cell.bounds.width() - 4f) {
                paint.textSize *= ((cell.bounds.width() - 4f).coerceAtLeast(1f) / paint.measureText(cell.key.label))
            }
            canvas.drawText(cell.key.label, cell.bounds.centerX(),
                cell.bounds.centerY() - (paint.ascent() + paint.descent()) / 2f, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                pointers.put(event.getPointerId(index), cells.indexOfFirst {
                    it.bounds.contains(event.getX(index), event.getY(index))
                })
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                pointers.delete(event.getPointerId(index))
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
            MotionEvent.ACTION_CANCEL -> pointers.clear()
        }
        invalidate()
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
