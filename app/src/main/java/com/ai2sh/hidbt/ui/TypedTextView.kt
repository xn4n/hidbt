package com.ai2sh.hidbt.ui

import android.content.Context
import android.text.TextUtils
import android.widget.TextView

/** One line with the text just sent to the host. It is kept in memory only and is cleared soon after typing stops. */
class TypedTextView(context: Context) : TextView(context) {
    private val typed = StringBuilder()
    private val clearLater = Runnable { clear() }

    /** When false, dots stand in for the text. */
    var revealed = true
        set(value) {
            field = value
            refresh()
        }

    init {
        isSingleLine = true
        ellipsize = TextUtils.TruncateAt.START // The end of the text is what was just typed.
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO // A screen reader must not speak hidden text.
        importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO
    }

    fun add(char: Char) {
        if (!isAttachedToWindow) return // Not part of the landscape layout.
        if (typed.length >= MAX_LENGTH) typed.deleteCharAt(0)
        typed.append(char)
        refresh()
        removeCallbacks(clearLater)
        postDelayed(clearLater, CLEAR_MS)
    }

    fun deleteLast() {
        if (typed.isEmpty()) return
        typed.deleteCharAt(typed.length - 1)
        refresh()
        removeCallbacks(clearLater)
        postDelayed(clearLater, CLEAR_MS)
    }

    fun clear() {
        removeCallbacks(clearLater)
        if (typed.isEmpty()) return
        typed.setLength(0)
        refresh()
    }

    override fun onDetachedFromWindow() {
        clear()
        super.onDetachedFromWindow()
    }

    private fun refresh() {
        text = if (revealed) typed.toString() else "•".repeat(typed.length)
    }

    private companion object {
        const val MAX_LENGTH = 80
        const val CLEAR_MS = 5000L
    }
}
