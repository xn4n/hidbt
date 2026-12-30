package com.ai2sh.hidbt

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import com.ai2sh.hidbt.ui.TouchpadView

/** Native system IME + touchpad UX prototype. No Bluetooth transport yet. */
class MainActivity : Activity() {
    private val colorBg = Color.rgb(18, 19, 21)
    private val surface = Color.rgb(31, 33, 37)
    private val colorFg = Color.rgb(239, 241, 245)
    private val accent = Color.rgb(176, 198, 236)
    private val modifiers = linkedSetOf<String>()
    private val modifierButtons = mutableMapOf<String, Button>()
    private lateinit var editor: EditText
    private lateinit var status: TextView
    private lateinit var toggle: Button
    private lateinit var touchpad: TouchpadView
    private var keyboardRequested = true
    private var keyboardVisible = false
    private var firstFocus = true
    private var overflowOpen = false
    private var lastStatus = ""
    private val imm get() = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keyboardRequested = savedInstanceState?.getBoolean("keyboardRequested", true) ?: true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorBg)
            isFocusableInTouchMode = true
        }
        status = TextView(this).apply {
            text = "Disconnected"
            textSize = 11f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(10), 0)
            setTextColor(Color.rgb(160, 166, 177))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE
        }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(6), 0)
        }
        header.addView(TextView(this).apply {
            text = "HIDBT"
            textSize = 16f
            setTextColor(colorFg)
            setTypeface(typeface, Typeface.BOLD)
        })
        editor = EditText(this).apply {
            // Keep a real, attached editor for the system IME without drawing a text field.
            alpha = 0f
            isCursorVisible = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            isFocusableInTouchMode = true
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 1
            setHorizontallyScrolling(true)
            imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_ENTER_ACTION
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            setPadding(0, 0, 0, 0)
            background = null
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (count > 0 || before > 0) {
                        val label = if (count > 0) "Text edited" else "Text deleted"
                        showStatus((modifiers + label).joinToString(" + "))
                        clearModifiers()
                    }
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        header.addView(editor, LinearLayout.LayoutParams(1, 1))
        header.addView(status, LinearLayout.LayoutParams(0, -1, 1f))

        toggle = actionButton("Keyboard") {
            val show = if (Build.VERSION.SDK_INT >= 30) !keyboardVisible else !keyboardRequested
            if (show) showKeyboard() else hideKeyboard()
        }
        header.addView(toggle, LinearLayout.LayoutParams(dp(100), dp(44)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(48)))

        touchpad = TouchpadView(this) { event -> showStatus(event) }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val mouse = LinearLayout(this)
        listOf("Left click", "Right click").forEach { label ->
            mouse.addView(actionButton(label) { showStatus(label) }, keyParams())
        }
        controls.addView(mouse, LinearLayout.LayoutParams(-1, dp(44)))
        val shortcuts = LinearLayout(this)
        listOf("Esc", "Tab", "Ctrl", "Alt", "Super").forEach { key ->
            val isModifier = key in listOf("Ctrl", "Alt", "Super")
            val button = actionButton(key) {
                if (isModifier) {
                    if (!modifiers.add(key)) modifiers.remove(key)
                    refreshModifiers()
                } else shortcut(key)
            }
            if (isModifier) modifierButtons[key] = button
            shortcuts.addView(button, keyParams())
        }
        val more = actionButton("⋯") {}
        more.contentDescription = "More keyboard shortcuts"
        more.setOnClickListener {
            val popup = PopupMenu(this, more)
            (listOf("Shift", "Caps Lock", "Home", "End", "Page Up", "Page Down", "Insert", "Delete",
                "Left arrow", "Up arrow", "Down arrow", "Right arrow") + (1..12).map { "F" + it }).forEach {
                popup.menu.add(it)
            }
            popup.setOnMenuItemClickListener {
                if (it.title == "Shift") {
                    if (!modifiers.add("Shift")) modifiers.remove("Shift")
                    showStatus(if ("Shift" in modifiers) "Shift selected" else "Shift released")
                } else shortcut(it.title.toString())
                true
            }
            popup.setOnDismissListener { overflowOpen = false }
            overflowOpen = true
            popup.show()
        }
        shortcuts.addView(more, keyParams())
        controls.addView(shortcuts, LinearLayout.LayoutParams(-1, dp(44)))

        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape) {
            val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            body.addView(touchpad, LinearLayout.LayoutParams(0, -1, 1f))
            body.addView(controls, LinearLayout.LayoutParams(dp(280), -1).apply { gravity = Gravity.BOTTOM })
            root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        } else {
            root.addView(touchpad, LinearLayout.LayoutParams(-1, 0, 1f))
            root.addView(controls, LinearLayout.LayoutParams(-1, -2))
        }

        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val ime = insets.getInsets(WindowInsets.Type.ime())
                keyboardVisible = insets.isVisible(WindowInsets.Type.ime())
                view.setPadding(safe.left, safe.top, safe.right, maxOf(safe.bottom, ime.bottom))
                toggle.text = if (keyboardVisible) "Hide keys" else "Keyboard"
                insets
            }
        }
        setContentView(root)
        if (keyboardRequested) editor.requestFocus() else root.requestFocus()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && firstFocus) {
            firstFocus = false
            if (keyboardRequested) editor.post { showKeyboard() }
        }
        // The overflow popup takes window focus; keep modifiers so they combine with its keys.
        if (!hasFocus && !overflowOpen && ::status.isInitialized) clearModifiers()
    }

    override fun onPause() {
        clearModifiers()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("keyboardRequested", if (Build.VERSION.SDK_INT >= 30) keyboardVisible else keyboardRequested)
        super.onSaveInstanceState(outState)
    }

    private fun showKeyboard() {
        keyboardRequested = true
        editor.requestFocus()
        if (Build.VERSION.SDK_INT >= 30) editor.windowInsetsController?.show(WindowInsets.Type.ime())
        else imm.showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        keyboardRequested = false
        if (Build.VERSION.SDK_INT >= 30) editor.windowInsetsController?.hide(WindowInsets.Type.ime())
        else imm.hideSoftInputFromWindow(editor.windowToken, 0)
        clearModifiers()
    }

    private fun shortcut(key: String) {
        showStatus((modifiers + key).joinToString(" + "))
        clearModifiers()
    }

    private fun clearModifiers() {
        modifiers.clear()
        refreshModifiers()
    }

    private fun refreshModifiers() {
        modifierButtons.forEach { (label, button) ->
            val selected = label in modifiers
            button.isSelected = selected
            button.setTextColor(if (selected) colorBg else colorFg)
            button.background = rounded(if (selected) accent else surface, 8)
        }
    }

    private fun showStatus(event: String) {
        if (!::status.isInitialized || lastStatus == event) return
        lastStatus = event
        // Preview events stay local; the header reports connection status only.
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun keyParams() = LinearLayout.LayoutParams(0, -1, 1f).apply {
        setMargins(dp(2), dp(2), dp(2), dp(2))
    }
    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        setTextColor(colorFg)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(2), 0, dp(2), 0)
        background = rounded(surface, 8)
        isFocusable = false // Keep the actual Android IME editor focused on touch.
        setOnClickListener { action() }
    }
}
