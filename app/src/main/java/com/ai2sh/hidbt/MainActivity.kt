package com.ai2sh.hidbt

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.ai2sh.hidbt.core.bluetooth.HidConnection
import com.ai2sh.hidbt.core.hid.HidReports
import com.ai2sh.hidbt.ui.TouchpadView

/** Touchpad, extra keys and system IME. Text typed with the IME is not sent to the host yet. */
class MainActivity : Activity() {
    private val colorBg = Color.rgb(18, 19, 21)
    private val surface = Color.rgb(31, 33, 37)
    private val colorFg = Color.rgb(239, 241, 245)
    private val pressed = Color.rgb(74, 80, 92)
    private val accent = Color.rgb(176, 198, 236)
    private val modifiers = linkedSetOf<String>()
    private val modifierButtons = mutableMapOf<String, Button>()
    private lateinit var editor: EditText
    private lateinit var status: Button
    private lateinit var toggle: Button
    private lateinit var touchpad: TouchpadView
    private var keyboardRequested = true
    private var keyboardVisible = false
    private var firstFocus = true
    private var shownState = HidConnection.State.OFF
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
        status = actionButton("Connect") { openDevices() }.apply {
            ellipsize = android.text.TextUtils.TruncateAt.END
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
                    if (count > 0 || before > 0) clearModifiers()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        header.addView(editor, LinearLayout.LayoutParams(1, 1))
        header.addView(status, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(10), 0, dp(4), 0) })

        toggle = actionButton("Keyboard") {
            val show = if (Build.VERSION.SDK_INT >= 30) !keyboardVisible else !keyboardRequested
            if (show) showKeyboard() else hideKeyboard()
        }
        header.addView(toggle, LinearLayout.LayoutParams(dp(100), dp(44)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(48)))

        touchpad = TouchpadView(this, object : TouchpadView.Listener {
            override fun onMove(dx: Float, dy: Float) = HidConnection.move(dx * POINTER_SPEED, dy * POINTER_SPEED, 0f)
            override fun onScroll(dy: Float) = HidConnection.move(0f, 0f, dy / SCROLL_STEP_DP)
            override fun onTap() = HidConnection.click(HidReports.BUTTON_LEFT)
        })
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val mouse = LinearLayout(this)
        listOf("Left click" to HidReports.BUTTON_LEFT, "Right click" to HidReports.BUTTON_RIGHT).forEach { (label, button) ->
            mouse.addView(actionButton(label) { HidConnection.click(button) }, keyParams())
        }
        controls.addView(mouse, LinearLayout.LayoutParams(-1, dp(44)))
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val panelWidth = if (landscape) 280 else resources.configuration.screenWidthDp
        controls.addView(keyPanel(dp(panelWidth)), LinearLayout.LayoutParams(-1, -2))
        if (landscape) {
            val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            body.addView(touchpad, LinearLayout.LayoutParams(0, -1, 1f))
            // With the IME open there may not be room for every row, so let them scroll.
            val scroller = object : ScrollView(this) {
                override fun shouldDelayChildPressedState() = false
            }.apply {
                isFocusable = false
                isVerticalScrollBarEnabled = false
                addView(controls)
            }
            body.addView(scroller, LinearLayout.LayoutParams(dp(panelWidth), -1))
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
        if (!hasFocus) clearModifiers()
    }

    override fun onResume() {
        super.onResume()
        HidConnection.onStateChanged = ::showConnection
        if (hasBluetoothPermission()) HidConnection.start(this)
        showConnection()
    }

    override fun onPause() {
        clearModifiers()
        HidConnection.releaseAll()
        super.onPause()
    }

    override fun onDestroy() {
        // After rotation the new Activity has already replaced the listener.
        if (HidConnection.onStateChanged == ::showConnection) HidConnection.onStateChanged = null
        super.onDestroy()
    }

    private fun showConnection() {
        val state = HidConnection.state
        status.text = when (state) {
            HidConnection.State.OFF, HidConnection.State.READY -> "Connect"
            HidConnection.State.STARTING -> "Starting…"
            HidConnection.State.UNAVAILABLE -> "Unavailable"
            HidConnection.State.PAIRING -> "Pairing…"
            HidConnection.State.CONNECTING -> "Connecting…"
            HidConnection.State.CONNECTED -> HidConnection.hostName ?: "Connected"
        }
        if (shownState == HidConnection.State.CONNECTING && state == HidConnection.State.READY) {
            Toast.makeText(this, "Could not connect. On the other device, remove this phone, then pair it again here.",
                Toast.LENGTH_LONG).show()
        }
        shownState = state
    }

    private fun hasBluetoothPermission() = Build.VERSION.SDK_INT < 31 ||
        bluetoothPermissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    @SuppressLint("MissingPermission") // Checked first.
    private fun openDevices() {
        if (!hasBluetoothPermission()) {
            requestPermissions(bluetoothPermissions, REQUEST_PERMISSION)
            return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter != null && !adapter.isEnabled) {
            startActivityForResult(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQUEST_ENABLE)
            return
        }
        HidConnection.start(this)
        if (adapter == null || HidConnection.state == HidConnection.State.UNAVAILABLE) {
            AlertDialog.Builder(this)
                .setTitle("Bluetooth keyboard unavailable")
                .setMessage("This phone did not let HIDBT act as a Bluetooth keyboard. It may not support this, or another app may be using it.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val devices = adapter.bondedDevices.toList()
        val dialog = AlertDialog.Builder(this)
            .setTitle("Connect to")
            .setItems((devices.map { it.name ?: "Unnamed device" } + "Pair a new device").toTypedArray()) { _, index ->
                if (index < devices.size) HidConnection.select(devices[index])
                else startActivityForResult(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                    .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, HidConnection.PAIRING_SECONDS), REQUEST_DISCOVERABLE)
            }
            .setNegativeButton("Cancel", null)
        if (HidConnection.state == HidConnection.State.CONNECTED) {
            dialog.setNeutralButton("Disconnect") { _, _ -> HidConnection.disconnect() }
        }
        dialog.show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_PERMISSION || grantResults.isEmpty()) return
        if (hasBluetoothPermission()) openDevices()
        else Toast.makeText(this, "Allow Nearby devices for HIDBT in Android settings to connect.", Toast.LENGTH_LONG).show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_CANCELED) return
        if (requestCode == REQUEST_ENABLE) openDevices()
        if (requestCode == REQUEST_DISCOVERABLE) {
            HidConnection.pair()
            Toast.makeText(this, "On the other device, open Bluetooth settings and choose this phone.", Toast.LENGTH_LONG).show()
        }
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

    /** Three rows of extra keys that scroll sideways together. */
    private fun keyPanel(width: Int): View {
        // Phones show half of the next key as a hint that the panel scrolls; wide screens fit all ten columns.
        val columnWidth = (width / if (width >= dp(600)) 10f else 6.5f).toInt()
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        keyRows.forEach { keys ->
            val row = LinearLayout(this)
            keys.forEach { key ->
                val isModifier = key in modifierKeys
                val button = actionButton(shortLabels[key] ?: key) {
                    if (isModifier) {
                        if (!modifiers.add(key)) modifiers.remove(key)
                        refreshModifiers()
                    } else shortcut(key)
                }
                button.contentDescription = key
                if (isModifier) modifierButtons[key] = button
                val columns = if (key == "Delete") 2 else 1
                row.addView(button, keyParams().apply { this.width = columnWidth * columns - dp(4); weight = 0f })
            }
            rows.addView(row, LinearLayout.LayoutParams(-2, dp(44)))
        }
        return object : HorizontalScrollView(this) {
            // Show the pressed color immediately instead of waiting to rule out a scroll.
            override fun shouldDelayChildPressedState() = false
        }.apply {
            isFocusable = false
            isHorizontalScrollBarEnabled = false
            addView(rows)
        }
    }

    private fun shortcut(key: String) {
        val modifierMask = modifiers.fold(0) { mask, name -> mask or HidReports.modifierBits.getValue(name) }
        HidConnection.tapKey(modifierMask, HidReports.keyUsages.getValue(key))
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
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun keyBackground() = object : StateListDrawable() {
        override fun onStateChange(stateSet: IntArray): Boolean {
            // Show a press at once and fade it out on release, so quick taps stay visible.
            // 1 ms, not 0: DrawableContainer divides by this when a press interrupts a fade.
            setExitFadeDuration(if (android.R.attr.state_pressed in stateSet) 1 else 150)
            return super.onStateChange(stateSet)
        }
    }.apply {
        addState(intArrayOf(android.R.attr.state_pressed), rounded(pressed, 8))
        addState(intArrayOf(android.R.attr.state_selected), rounded(accent, 8))
        addState(intArrayOf(), rounded(surface, 8))
    }
    private fun keyParams() = LinearLayout.LayoutParams(0, -1, 1f).apply {
        setMargins(dp(2), dp(2), dp(2), dp(2))
    }
    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        maxLines = 1
        // 12sp, shrinking only when a label does not fit its key.
        setAutoSizeTextTypeUniformWithConfiguration(8, 12, 1, TypedValue.COMPLEX_UNIT_SP)
        isAllCaps = false
        setTextColor(colorFg)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(2), 0, dp(2), 0)
        background = keyBackground()
        isFocusable = false // Keep the actual Android IME editor focused on touch.
        setOnClickListener { action() }
    }

    private companion object {
        const val REQUEST_PERMISSION = 1
        const val REQUEST_ENABLE = 2
        const val REQUEST_DISCOVERABLE = 3
        const val POINTER_SPEED = 1.5f // Mouse steps per dp.
        const val SCROLL_STEP_DP = 24f // Finger travel per wheel step.
        val bluetoothPermissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
        val modifierKeys = setOf("Ctrl", "Alt", "Super", "Shift")
        val keyRows = listOf(
            listOf("Esc", "Tab", "Ctrl", "Alt", "Super", "Shift", "F1", "F2", "F3", "F4"),
            listOf("Home", "Up arrow", "End", "Page Up", "Insert", "Caps Lock", "F5", "F6", "F7", "F8"),
            listOf("Left arrow", "Down arrow", "Right arrow", "Page Down", "Delete", "F9", "F10", "F11", "F12")
        )
        val shortLabels = mapOf(
            "Up arrow" to "↑", "Down arrow" to "↓", "Left arrow" to "←", "Right arrow" to "→",
            "Page Up" to "PgUp", "Page Down" to "PgDn", "Insert" to "Ins", "Delete" to "Del", "Caps Lock" to "Caps"
        )
    }
}
