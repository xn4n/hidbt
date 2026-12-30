package com.ai2sh.hidbt.ui

import android.content.Context
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

/**
 * Invisible target for the system keyboard. Text is passed on once the keyboard commits it and is then dropped;
 * text still being composed stays here.
 */
class HostInputView(context: Context, private val listener: Listener) : View(context) {
    interface Listener {
        fun onText(text: String)
        /** A key name from HidReports.keyUsages. */
        fun onKey(key: String)
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO
    }

    override fun onCheckIsTextEditor() = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        // This type makes keyboards commit each letter at once instead of holding a word for autocorrect.
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        outAttrs.imeOptions = EditorInfo.IME_ACTION_NONE or EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
            EditorInfo.IME_FLAG_NO_ENTER_ACTION
        outAttrs.initialSelStart = 0
        outAttrs.initialSelEnd = 0
        return Connection()
    }

    private inner class Connection : BaseInputConnection(this, true) {
        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            super.commitText(text, newCursorPosition)
            return flush()
        }

        override fun finishComposingText(): Boolean {
            super.finishComposingText()
            return flush()
        }

        override fun closeConnection() {
            editable?.clear() // An unfinished word is not sent when the keyboard goes away.
            super.closeConnection()
        }

        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            // Sent text is not kept here, so deleting it means pressing the keys on the host.
            if (editable.isNullOrEmpty()) {
                repeat(beforeLength.coerceIn(0, MAX_DELETE)) { listener.onKey("Backspace") }
                repeat(afterLength.coerceIn(0, MAX_DELETE)) { listener.onKey("Delete") }
                return true
            }
            return super.deleteSurroundingText(beforeLength, afterLength)
        }

        override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int) =
            deleteSurroundingText(beforeLength, afterLength)

        override fun performEditorAction(actionCode: Int): Boolean {
            listener.onKey("Enter")
            return true
        }

        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action != KeyEvent.ACTION_DOWN) return true
            val key = keyNames[event.keyCode]
            if (key != null) listener.onKey(key)
            else if (event.unicodeChar != 0) listener.onText(String(Character.toChars(event.unicodeChar)))
            return true
        }

        private fun flush(): Boolean {
            val content = editable ?: return true
            if (content.isEmpty()) return true
            val text = content.toString()
            content.clear()
            listener.onText(text)
            return true
        }
    }

    private companion object {
        const val MAX_DELETE = 100
        val keyNames = mapOf(
            KeyEvent.KEYCODE_ENTER to "Enter", KeyEvent.KEYCODE_NUMPAD_ENTER to "Enter",
            KeyEvent.KEYCODE_DEL to "Backspace", KeyEvent.KEYCODE_FORWARD_DEL to "Delete",
            KeyEvent.KEYCODE_TAB to "Tab", KeyEvent.KEYCODE_ESCAPE to "Esc",
            KeyEvent.KEYCODE_DPAD_LEFT to "Left arrow", KeyEvent.KEYCODE_DPAD_RIGHT to "Right arrow",
            KeyEvent.KEYCODE_DPAD_UP to "Up arrow", KeyEvent.KEYCODE_DPAD_DOWN to "Down arrow",
            KeyEvent.KEYCODE_MOVE_HOME to "Home", KeyEvent.KEYCODE_MOVE_END to "End",
            KeyEvent.KEYCODE_PAGE_UP to "Page Up", KeyEvent.KEYCODE_PAGE_DOWN to "Page Down"
        )
    }
}
