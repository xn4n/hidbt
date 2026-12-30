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
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Toast
import com.ai2sh.hidbt.core.bluetooth.HidConnection
import com.ai2sh.hidbt.core.hid.HidReports
import com.ai2sh.hidbt.ui.HostInputView
import com.ai2sh.hidbt.ui.TouchpadView
import com.ai2sh.hidbt.ui.TypedTextView

/** Touchpad, extra keys and system IME, all sent to the connected host. */
class MainActivity : Activity() {
    private val colorBg = Color.rgb(18, 19, 21)
    private val surface = Color.rgb(31, 33, 37)
    private val colorFg = Color.rgb(239, 241, 245)
    private val pressed = Color.rgb(74, 80, 92)
    private val accent = Color.rgb(176, 198, 236)
    private val modifiers = linkedSetOf<String>()
    private val modifierButtons = mutableMapOf<String, Button>()
    private lateinit var editor: HostInputView
    private lateinit var status: Button
    private lateinit var touchpad: TouchpadView
    private lateinit var typed: TypedTextView
    private var keyboardVisible = false
    private var keyboardParts = emptyList<View>() // Shown only together with the system keyboard.
    private var showKeyboardOnFocus = false
    private var shownState = HidConnection.State.OFF
    private val imm get() = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showKeyboardOnFocus = savedInstanceState?.getBoolean("keyboardRequested", true) ?: true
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
            setPadding(dp(2), 0, dp(2), 0) // Lines up with the keys below.
        }
        editor = HostInputView(this, object : HostInputView.Listener {
            override fun onText(text: String) = typeText(text)
            override fun onKey(key: String) = shortcut(key)
        })
        header.addView(editor, LinearLayout.LayoutParams(1, 1))
        header.addView(status, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(0, 0, dp(4), 0) })

        val mode = ImageButton(this).apply {
            setImageResource(R.drawable.ic_keyboard)
            contentDescription = "Input mode: Keyboard"
            background = keyBackground()
            isFocusable = false
        }
        mode.setOnClickListener {
            PopupMenu(this, mode).apply {
                menu.add("Keyboard").isChecked = true
                menu.setGroupCheckable(0, true, true)
                setOnMenuItemClickListener {
                    // The IME can only open once the menu has given window focus back.
                    if (hasWindowFocus()) showKeyboard() else showKeyboardOnFocus = true
                    true
                }
            }.show()
        }
        header.addView(mode, LinearLayout.LayoutParams(dp(56), dp(44)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(48)))

        touchpad = TouchpadView(this, object : TouchpadView.Listener {
            override fun onMove(dx: Float, dy: Float) = HidConnection.move(dx * POINTER_SPEED, dy * POINTER_SPEED, 0f)
            override fun onScroll(dy: Float) = HidConnection.move(0f, 0f, dy / SCROLL_STEP_DP)
            override fun onTap() = HidConnection.click(HidReports.BUTTON_LEFT)
        })
        typed = TypedTextView(this).apply {
            setTextColor(colorFg)
            textSize = 13f
            includeFontPadding = false
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(10), 0)
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val mouse = LinearLayout(this)
        listOf("Left click" to HidReports.BUTTON_LEFT, "Right click" to HidReports.BUTTON_RIGHT).forEach { (label, button) ->
            mouse.addView(actionButton(label) { HidConnection.click(button) }, keyParams())
        }
        controls.addView(mouse, LinearLayout.LayoutParams(-1, dp(44)))
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val keys = keyPanel()
        controls.addView(keys, LinearLayout.LayoutParams(-1, -2))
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
            body.addView(scroller, LinearLayout.LayoutParams(dp(280), -1))
            root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        } else {
            root.addView(touchpad, LinearLayout.LayoutParams(-1, 0, 1f))
            val typedRow = typedRow()
            controls.addView(typedRow, LinearLayout.LayoutParams(-1, dp(30)))
            root.addView(controls, LinearLayout.LayoutParams(-1, -2))
            // Older versions do not tell whether the keyboard is open, so everything stays visible there.
            if (Build.VERSION.SDK_INT >= 30) keyboardParts = listOf(keys, typedRow)
        }

        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val ime = insets.getInsets(WindowInsets.Type.ime())
                val wasVisible = keyboardVisible
                keyboardVisible = insets.isVisible(WindowInsets.Type.ime())
                keyboardParts.forEach { it.visibility = if (keyboardVisible) View.VISIBLE else View.GONE }
                if (wasVisible && !keyboardVisible) {
                    clearModifiers() // Their buttons may be hidden now.
                    typed.clear()
                }
                view.setPadding(safe.left, safe.top, safe.right, maxOf(safe.bottom, ime.bottom))
                insets
            }
        }
        setContentView(root)
        if (showKeyboardOnFocus) editor.requestFocus() else root.requestFocus()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && showKeyboardOnFocus) {
            showKeyboardOnFocus = false
            editor.post { showKeyboard() }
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
        typed.clear()
        clearModifiers()
        HidConnection.releaseAll()
        super.onPause()
    }

    override fun onStop() {
        HidConnection.stop()
        super.onStop()
    }

    override fun onDestroy() {
        // After rotation the new Activity has already replaced the listener.
        if (HidConnection.onStateChanged == ::showConnection) HidConnection.onStateChanged = null
        super.onDestroy()
    }

    @SuppressLint("MissingPermission") // A host can only be waiting after permission was granted.
    private fun showConnection() {
        val state = HidConnection.state
        if (state != HidConnection.State.CONNECTED) typed.clear()
        status.text = when (state) {
            HidConnection.State.OFF -> "Connect"
            HidConnection.State.READY -> HidConnection.waitingHost?.let { "Use ${it.name ?: "this device"}" } ?: "Connect"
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
            requestPermissions(bluetoothPermissions + notificationPermission, REQUEST_PERMISSION)
            return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter != null && !adapter.isEnabled) {
            startActivityForResult(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQUEST_ENABLE)
            return
        }
        if (adapter == null || HidConnection.state == HidConnection.State.UNAVAILABLE) {
            AlertDialog.Builder(this)
                .setTitle("Bluetooth keyboard unavailable")
                .setMessage("Android did not let HIDBT act as a Bluetooth keyboard. Try again, or turn Bluetooth off and on. " +
                    "If it never works, this phone may not support it or another app may be using it.")
                .setPositiveButton("Try again") { _, _ -> HidConnection.start(this) }
                .setNegativeButton("Cancel", null)
                .show()
            return
        }
        HidConnection.start(this)
        HidConnection.waitingHost?.let {
            HidConnection.select(it)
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
        outState.putBoolean("keyboardRequested", Build.VERSION.SDK_INT < 30 || keyboardVisible)
        super.onSaveInstanceState(outState)
    }

    private fun showKeyboard() {
        editor.requestFocus()
        if (Build.VERSION.SDK_INT >= 30) editor.windowInsetsController?.show(WindowInsets.Type.ime())
        else imm.showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
    }

    /** The text just typed, with an eye button that shows or hides it. Only the choice is saved, never the text. */
    private fun typedRow(): View {
        val preferences = getPreferences(Context.MODE_PRIVATE)
        val eye = ImageButton(this).apply {
            background = keyBackground()
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(0, dp(4), 0, dp(4))
            isFocusable = false
        }
        fun show(revealed: Boolean) {
            typed.revealed = revealed
            eye.setImageResource(if (revealed) R.drawable.ic_eye else R.drawable.ic_eye_off)
            eye.contentDescription = if (revealed) "Hide typed text" else "Show typed text"
        }
        show(preferences.getBoolean(SHOW_TYPED, true))
        eye.setOnClickListener {
            show(!typed.revealed)
            preferences.edit().putBoolean(SHOW_TYPED, typed.revealed).apply()
        }
        return LinearLayout(this).apply {
            addView(typed, LinearLayout.LayoutParams(0, -1, 1f))
            addView(eye, LinearLayout.LayoutParams(dp(44), -1).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
        }
    }

    /** Three rows of extra keys. F1–F12 are typed with Fn. */
    private fun keyPanel(): View {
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
                row.addView(button, keyParams())
            }
            rows.addView(row, LinearLayout.LayoutParams(-1, dp(44)))
        }
        return rows
    }

    private fun shortcut(key: String) {
        // Other keys can move the cursor or change the text on the host, so the line would no longer match it.
        if (key == "Backspace" && modifierMask() == 0) typed.deleteLast() else typed.clear()
        HidConnection.tapKeys(HidReports.key(modifierMask(), HidReports.keyUsages.getValue(key)))
        clearModifiers()
    }

    private fun typeText(text: String) {
        val fnKey = if ("Fn" in modifiers) fnKeys[text.singleOrNull()?.lowercaseChar()] else null
        if (fnKey != null) {
            shortcut(fnKey)
            return
        }
        val keys = text.map { HidReports.keyFor(it) }
        val sendable = keys.filter { it != 0 }.toIntArray()
        if (sendable.isNotEmpty()) {
            // Selected modifiers belong to the first key only.
            sendable[0] = sendable[0] or HidReports.key(modifierMask(), 0)
            HidConnection.tapKeys(*sendable)
            if (HidConnection.state == HidConnection.State.CONNECTED) {
                sendable.forEach { key -> HidReports.charFor(key)?.let(typed::add) ?: typed.clear() }
            }
        }
        if (sendable.size < keys.size && HidConnection.state == HidConnection.State.CONNECTED) {
            Toast.makeText(this, "Some characters, such as emoji and accented letters, cannot be sent.", Toast.LENGTH_SHORT).show()
        }
        clearModifiers()
    }

    private fun modifierMask() = modifiers.fold(0) { mask, name -> mask or (HidReports.modifierBits[name] ?: 0) } // Fn is local.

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
        const val SHOW_TYPED = "showTypedText"
        const val POINTER_SPEED = 1.5f // Mouse steps per dp.
        const val SCROLL_STEP_DP = 24f // Finger travel per wheel step.
        val bluetoothPermissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
        // Optional: without it the connection still works, but its notification is hidden.
        val notificationPermission =
            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()
        val modifierKeys = setOf("Ctrl", "Alt", "Super", "Shift", "Fn")
        val keyRows = listOf(
            listOf("Esc", "Tab", "Ctrl", "Alt", "Super", "Shift"),
            listOf("Home", "Up arrow", "End", "Page Up", "Delete"),
            listOf("Left arrow", "Down arrow", "Right arrow", "Page Down", "Fn")
        )
        // Q and W sit under 1 and 2 on a phone keyboard, where - and = are on another page.
        val fnKeys = "1234567890qw".mapIndexed { i, char -> char to "F${i + 1}" }.toMap()
        val shortLabels = mapOf(
            "Up arrow" to "↑", "Down arrow" to "↓", "Left arrow" to "←", "Right arrow" to "→",
            "Page Up" to "PgUp", "Page Down" to "PgDn", "Delete" to "Del"
        )
    }
}
