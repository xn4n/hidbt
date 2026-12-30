package com.ai2sh.hidbt.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.SparseIntArray
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets

/** Visual-only prototype. No Bluetooth reports are sent. */
class KeyboardPreviewView(context: Context) : View(context) {
    private data class Key(val label: String, val weight: Float = 1f)
    private data class Cell(val key: Key, val bounds: RectF)
    private enum class Layer { ABC, NUM, FN }
    private fun row(vararg labels: String) = labels.map { Key(it) }
    private val functionKeys = row("F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12")
    private val landscapeRows = listOf(
        row("Esc") + functionKeys,
        row("`", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=") + Key("⌫", 1.5f),
        listOf(Key("Tab", 1.5f)) + row("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "[", "]", "\\"),
        listOf(Key("Caps", 1.6f)) + row("A", "S", "D", "F", "G", "H", "J", "K", "L", ";", "'") + Key("Enter", 1.8f),
        listOf(Key("Shift", 2f)) + row("Z", "X", "C", "V", "B", "N", "M", ",", ".", "/") + Key("Shift", 2f),
        listOf(Key("Ctrl", 1.5f), Key("Alt", 1.5f), Key("Super", 1.5f), Key("Space", 5f)) + row("←", "↑", "↓", "→")
    )
    private var layer = Layer.ABC
    private fun portraitRows(): List<List<Key>> {
        val top = row("Esc", "Tab", "Ctrl", "Alt", "Super")
        val nav = row("Home", "End", "←", "↑", "↓", "→")
        val content = when (layer) {
            Layer.ABC -> listOf(
                row("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
                row("A", "S", "D", "F", "G", "H", "J", "K", "L"),
                listOf(Key("Shift", 1.4f)) + row("Z", "X", "C", "V", "B", "N", "M") + Key("⌫", 1.4f)
            )
            Layer.NUM -> listOf(
                row("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                row("-", "=", "[", "]", "\\", ";", "'", ",", ".", "/"),
                row("`", "!", "@", "#", "$", "%", "&", "*", "(", ")"),
                row("Shift", "Caps", "?", ":", "+", "⌫")
            )
            Layer.FN -> listOf(
                functionKeys.take(6),
                functionKeys.drop(6),
                row("Ins", "Del", "PgUp", "PgDn", "Caps", "⌫")
            )
        }
        return listOf(top, nav, row("ABC", "123", "Fn")) + content +
            listOf(listOf(Key(",", 1f), Key("Space", 5f), Key(".", 1f), Key("Enter", 2f)))
    }
    private val cells = mutableListOf<Cell>()
    private val pointers = SparseIntArray()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private var header = 0f
    private var safeLeft = 0
    private var safeTop = 0
    private var safeRight = 0
    private var safeBottom = 0
    private val portrait get() = height > width

    init {
        contentDescription = "HIDBT keyboard preview. Bluetooth is not connected."
        isClickable = true
    }

    @Suppress("DEPRECATION")
    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val cutout = insets.displayCutout
        val gestures = if (android.os.Build.VERSION.SDK_INT >= 29) insets.mandatorySystemGestureInsets else null
        safeLeft = maxOf(cutout?.safeInsetLeft ?: 0, gestures?.left ?: 0)
        safeTop = maxOf(cutout?.safeInsetTop ?: 0, gestures?.top ?: 0)
        safeRight = maxOf(cutout?.safeInsetRight ?: 0, gestures?.right ?: 0)
        safeBottom = maxOf(cutout?.safeInsetBottom ?: 0, gestures?.bottom ?: 0)
        rebuild()
        return insets
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
    }

    private fun rebuild() {
        pointers.clear()
        cells.clear()
        if (width <= 0 || height <= 0) return
        val rows = if (portrait) portraitRows() else landscapeRows
        val gap = (if (portrait) 3f else 4f) * density
        val side = (if (portrait) 6f else 10f) * density
        header = 38f * density
        val left = safeLeft + side
        val right = width - safeRight - side
        val availableHeight = (height - safeTop - safeBottom - header - gap * (rows.size + 1)).coerceAtLeast(1f)
        val rowHeight = if (portrait) minOf(availableHeight / rows.size, 66f * density) else availableHeight / rows.size
        // Place the portrait keyboard near the thumbs, not stretched to fill tall displays.
        val startY = if (portrait) maxOf(safeTop + header + gap, height - safeBottom - gap - rows.size * (rowHeight + gap) + gap)
            else safeTop + header + gap
        rows.forEachIndexed { index, row ->
            val available = (right - left - gap * (row.size - 1)).coerceAtLeast(1f)
            val unit = available / row.sumOf { it.weight.toDouble() }.toFloat()
            var x = left
            val y = startY + index * (rowHeight + gap)
            row.forEach { key ->
                val end = x + unit * key.weight
                cells.add(Cell(key, RectF(x, y, end, y + rowHeight)))
                x = end + gap
            }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(16, 17, 19))
        paint.color = Color.LTGRAY
        paint.textSize = 12f * density
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("HIDBT  •  UI preview  •  Disconnected", safeLeft + 12f * density, safeTop + header * 0.65f, paint)
        paint.textAlign = Paint.Align.CENTER
        for (i in cells.indices) {
            val cell = cells[i]
            var pressed = false
            for (j in 0 until pointers.size()) if (pointers.valueAt(j) == i) pressed = true
            val selected = portrait && when (cell.key.label) {
                "ABC" -> layer == Layer.ABC
                "123" -> layer == Layer.NUM
                "Fn" -> layer == Layer.FN
                else -> false
            }
            paint.color = when {
                pressed -> Color.rgb(54, 105, 180)
                selected -> Color.rgb(45, 70, 105)
                cell.key.label.length > 1 -> Color.rgb(39, 42, 48)
                else -> Color.rgb(49, 52, 58)
            }
            canvas.drawRoundRect(cell.bounds, 6f * density, 6f * density, paint)
            paint.color = Color.WHITE
            paint.textSize = minOf((if (portrait) 19f else 16f) * density, cell.bounds.height() * 0.45f)
            val textWidth = paint.measureText(cell.key.label)
            val maxWidth = (cell.bounds.width() - 5f * density).coerceAtLeast(1f)
            if (textWidth > maxWidth) paint.textSize *= maxWidth / textWidth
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
                val pointer = event.getPointerId(index)
                val cell = cells.getOrNull(pointers.get(pointer, -1))
                pointers.delete(pointer)
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    if (portrait && cell != null && cell.bounds.contains(event.getX(index), event.getY(index))) {
                        val next = when (cell.key.label) {
                            "ABC" -> Layer.ABC
                            "123" -> Layer.NUM
                            "Fn" -> Layer.FN
                            else -> layer
                        }
                        if (next != layer) { layer = next; rebuild() }
                    }
                    pointers.clear()
                    performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> pointers.clear()
        }
        invalidate()
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) { pointers.clear(); invalidate() }
    }

    override fun performClick(): Boolean = super.performClick()
}
