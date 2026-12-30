package com.ai2sh.hidbt.core.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import com.ai2sh.hidbt.core.hid.HidReports

/**
 * Registers the phone as a Bluetooth keyboard and mouse and sends input to one host.
 *
 * Lives for the whole process, so rotation does not drop the connection. Android unregisters the app when it goes to
 * the background unless [HidService] runs, which this object keeps running while a host is connected; [start]
 * registers again and returns to the selected host. Registration can be refused while Android
 * is still clearing an earlier one, so it is retried. Call from the main thread, with Bluetooth permission granted. Input goes only to a host the user selected or paired from this app.
 */
@SuppressLint("MissingPermission", "StaticFieldLeak") // Only the application context is kept.
object HidConnection {
    enum class State { OFF, STARTING, UNAVAILABLE, READY, PAIRING, CONNECTING, CONNECTED }

    const val PAIRING_SECONDS = 120
    private const val SERVICE_TIMEOUT_MS = 5000L
    private const val RETRY_MS = 700L
    private const val CALLBACK_TIMEOUT_MS = 1500L
    private const val MAX_ATTEMPTS = 5
    private const val LINK_LOST_MS = 500L
    private const val KEEP_AWAKE_MS = 10_000L
    private const val KEEP_AWAKE_STEP_MS = 15L // At 50 ms the link still fell asleep at times.
    private const val KEY_GAP_MS = 5L // Keeps pasted text from overrunning the Bluetooth queue.

    var state = State.OFF
        private set
    var onStateChanged: (() -> Unit)? = null
    val hostName: String? get() = active?.name

    /** A host that connected by itself. It gets no input until the user selects it. */
    val waitingHost: BluetoothDevice? get() = if (state == State.READY) connected else null

    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var adapter: BluetoothAdapter? = null
    private var foreground = false
    private var attempts = 0
    private var serviceListener: ServiceListener? = null
    private var serviceTimedOut = false
    private var registering = false
    private var registered = false
    private var pairing = false
    private var reregisteredToConnect = false
    private var selected: BluetoothDevice? = null
    private var connected: BluetoothDevice? = null

    // Read by the sender thread.
    @Volatile private var hid: BluetoothHidDevice? = null
    @Volatile private var active: BluetoothDevice? = null

    fun start(context: Context) {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        this.adapter = adapter
        if (appContext == null) {
            appContext = context.applicationContext
            watchLink(context.applicationContext)
        }
        foreground = true
        attempts = 0
        if (adapter == null) {
            update(State.UNAVAILABLE)
            return
        }
        if (!adapter.isEnabled) {
            onUnregistered()
            return
        }
        if (registering) return
        if (registered) {
            if (!connectionIsStale()) return
            dropRegistration()
        }
        main.removeCallbacks(retry)
        val proxy = hid
        if (proxy != null) {
            register(proxy)
            return
        }
        update(State.STARTING)
        // Requested once: the system calls the same listener again after Bluetooth restarts.
        var requested = true
        if (serviceListener == null || serviceTimedOut) {
            val listener = ServiceListener()
            serviceListener = listener
            serviceTimedOut = false
            requested = adapter.getProfileProxy(context.applicationContext, listener, BluetoothProfile.HID_DEVICE)
        }
        // Without HID support the service never connects, and Android reports nothing.
        main.removeCallbacks(serviceTimeout)
        main.postDelayed(serviceTimeout, if (requested) SERVICE_TIMEOUT_MS else 0)
    }

    /** Stops retrying while the app is not visible; Android refuses registration then. */
    fun stop() {
        foreground = false
        registering = false
        main.removeCallbacks(retry)
    }

    fun select(device: BluetoothDevice) {
        endPairing()
        selected = device
        reregisteredToConnect = false
        connectSelected()
    }

    /** Accepts the next host that connects. The caller makes the phone discoverable. */
    fun pair() {
        disconnect()
        pairing = true
        main.postDelayed(pairingTimeout, PAIRING_SECONDS * 1000L)
        if (registered) update(State.PAIRING)
    }

    fun disconnect() {
        endPairing()
        releaseAll()
        selected = null
        active = null
        connected?.let { hid?.disconnect(it) }
        if (registered) update(State.READY)
    }

    private fun connectSelected() {
        val device = selected ?: return
        val proxy = hid
        val current = connected
        if (proxy == null || !registered) return // onAppStatusChanged continues.
        if (current == device) {
            active = device
            update(State.CONNECTED)
            return
        }
        active = null
        update(State.CONNECTING)
        if (current != null) proxy.disconnect(current) // onConnectionStateChanged continues.
        else if (!proxy.connect(device)) {
            if (!reregisteredToConnect) {
                // Android may have dropped the registration without telling this app.
                reregisteredToConnect = true
                dropRegistration()
                retryIn(RETRY_MS)
            } else {
                selected = null
                update(State.READY)
            }
        }
    }

    private fun register(proxy: BluetoothHidDevice) {
        if (attempts >= MAX_ATTEMPTS) {
            // Start from a new service connection next time.
            hid = null
            serviceListener = null
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
            update(State.UNAVAILABLE)
            return
        }
        attempts++
        update(State.STARTING)
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "HIDBT", "Keyboard and touchpad", "HIDBT", BluetoothHidDevice.SUBCLASS1_COMBO, HidReports.descriptor
        )
        registering = true
        // Android 13 always returns false here, even on success, so only onAppStatusChanged tells the outcome.
        proxy.registerApp(sdp, null, null, { main.post(it) }, callback)
        retryIn(CALLBACK_TIMEOUT_MS)
    }

    /** True when this app believes it is connected but Android does not, which happens if a notice was missed. */
    private fun connectionIsStale(): Boolean {
        val host = active ?: return false
        return hid?.getConnectionState(host) != BluetoothProfile.STATE_CONNECTED
    }

    private fun dropRegistration() {
        hid?.unregisterApp()
        onUnregistered()
    }

    private val checkConnection = Runnable {
        if (foreground && registered && connectionIsStale()) {
            dropRegistration()
            retryIn(RETRY_MS)
        }
    }

    /**
     * Some phones do not report the end of a HID connection that this app closed, so the Bluetooth link itself is
     * watched too. The link can only be reported lost by the system: the broadcast is protected.
     */
    private fun watchLink(context: Context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                @Suppress("DEPRECATION")
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                if (device == null || device != connected) return
                if (Build.VERSION.SDK_INT >= 33 && intent.getIntExtra(BluetoothDevice.EXTRA_TRANSPORT,
                        BluetoothDevice.TRANSPORT_BREDR) == BluetoothDevice.TRANSPORT_LE) return
                main.removeCallbacks(linkLost)
                main.postDelayed(linkLost, LINK_LOST_MS) // Leaves time for the normal notice.
            }
        }
        val filter = IntentFilter(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        else context.registerReceiver(receiver, filter)
    }

    /** The link ended without a HID notice. Registering again clears what Android still believes. */
    private val linkLost = Runnable {
        if (connected != null) {
            dropRegistration()
            retryIn(RETRY_MS)
        }
    }

    private fun retryIn(delayMs: Long) {
        main.removeCallbacks(retry)
        if (foreground) main.postDelayed(retry, delayMs)
    }

    private fun onUnregistered() {
        main.removeCallbacks(retry)
        main.removeCallbacks(linkLost)
        registering = false
        registered = false
        connected = null
        active = null
        update(State.OFF)
    }

    private fun endPairing() {
        pairing = false
        main.removeCallbacks(pairingTimeout)
    }

    private fun update(new: State) {
        state = new
        notifyChanged()
    }

    private fun notifyChanged() {
        // Kept until the host is really gone: on Android 13 unregistering while connected can block every later
        // registration until Bluetooth restarts.
        val needed = connected != null || state == State.CONNECTING || state == State.CONNECTED
        appContext?.let { HidService.sync(it, needed) }
        onStateChanged?.invoke()
    }

    private val retry = Runnable {
        // No answer to the last request: a leftover registration of this app may be blocking it.
        if (registering) hid?.unregisterApp()
        registering = false
        if (adapter?.isEnabled != true) onUnregistered() else hid?.let { register(it) }
    }
    private val serviceTimeout = Runnable {
        if (hid == null && state == State.STARTING) {
            serviceTimedOut = true
            update(State.UNAVAILABLE)
        }
    }
    private val pairingTimeout = Runnable {
        pairing = false
        if (state == State.PAIRING) update(State.READY)
    }

    /** One per request, so a late answer to an earlier request cannot disturb the connection in use. */
    private class ServiceListener : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (this !== serviceListener) {
                adapter?.closeProfileProxy(profile, proxy)
                return
            }
            main.removeCallbacks(serviceTimeout)
            serviceTimedOut = false
            hid = proxy as BluetoothHidDevice
            registered = false
            register(proxy)
        }

        override fun onServiceDisconnected(profile: Int) {
            if (this !== serviceListener) return
            hid = null
            onUnregistered()
        }
    }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, isRegistered: Boolean) {
            if (!isRegistered) {
                onUnregistered()
                // The notice can arrive late, after the user has already come back to the app.
                retryIn(RETRY_MS)
                return
            }
            main.removeCallbacks(retry)
            registering = false
            registered = true
            attempts = 0
            when {
                selected != null -> connectSelected()
                pairing -> update(State.PAIRING)
                else -> update(State.READY)
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    main.removeCallbacks(linkLost)
                    connected = device
                    reregisteredToConnect = false
                    if (pairing) {
                        endPairing()
                        selected = device
                    }
                    if (device == selected) connectSelected() else notifyChanged()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (device == connected) connected = null
                    if (device == active) active = null
                    when {
                        !registered -> Unit
                        device == selected -> update(State.READY)
                        selected != null && connected == null && state == State.CONNECTING -> connectSelected()
                        else -> notifyChanged()
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val size = when (id.toInt()) {
                HidReports.KEYBOARD_ID -> HidReports.KEYBOARD_SIZE
                HidReports.MOUSE_ID -> HidReports.MOUSE_SIZE
                else -> 0
            }
            // Every key is released right after it is pressed, so the resting state is always empty.
            if (type == BluetoothHidDevice.REPORT_TYPE_INPUT && size > 0) hid?.replyReport(device, type, id, ByteArray(size))
            else hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS) // Acknowledges the keyboard LEDs.
        }
    }

    // Reports leave from one thread, in order, so a slow Bluetooth stack cannot block touch handling.
    private val sender by lazy { Handler(HandlerThread("hid-sender").apply { start() }.looper) }
    private val keyboardReport = ByteArray(HidReports.KEYBOARD_SIZE)
    private val mouseReport = ByteArray(HidReports.MOUSE_SIZE)
    private val motionLock = Any()
    private var pendingX = 0f
    private var pendingY = 0f
    private var pendingWheel = 0f
    private var motionQueued = false
    private val sendMotion = Runnable {
        val x: Int
        val y: Int
        val wheel: Int
        synchronized(motionLock) {
            motionQueued = false
            // Whole steps go out; the fraction waits for the next movement.
            x = pendingX.toInt()
            y = pendingY.toInt()
            wheel = pendingWheel.toInt()
            pendingX -= x
            pendingY -= y
            pendingWheel -= wheel
        }
        sendMotion(x, y, wheel)
    }

    @Volatile private var lastInput = 0L
    @Volatile private var awake = false
    private var lastReport = 0L // Sender thread only.

    /**
     * An idle Bluetooth link sleeps, and the next key then waits for the host to listen again: up to 326 ms was
     * measured. Repeating the resting keyboard state keeps the link awake while the user is active.
     */
    private val keepAwake = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            if (active == null || now - lastInput > KEEP_AWAKE_MS) {
                awake = false
                return
            }
            if (now - lastReport >= KEEP_AWAKE_STEP_MS) sendKeyboard(0, 0)
            sender.postDelayed(this, KEEP_AWAKE_STEP_MS)
        }
    }

    private fun onInput() {
        lastInput = SystemClock.uptimeMillis()
        if (awake) return
        awake = true
        sender.postDelayed(keepAwake, KEEP_AWAKE_STEP_MS)
    }

    /** Presses and releases each key in order. Keys are packed by [HidReports.key]. */
    fun tapKeys(vararg keys: Int) {
        val host = active ?: return
        onInput()
        sender.post {
            for (i in keys.indices) {
                if (active != host) return@post // Never finish the text on another host.
                if (i > 0) SystemClock.sleep(KEY_GAP_MS)
                sendKeyboard(keys[i] shr 8, keys[i] and 0xFF)
                sendKeyboard(0, 0)
            }
        }
    }

    fun click(button: Int) {
        if (active == null) return
        onInput()
        val x: Int
        val y: Int
        val wheel: Int
        synchronized(motionLock) {
            // Movement made before the click must arrive before it, and later movement after it.
            sender.removeCallbacks(sendMotion)
            motionQueued = false
            x = pendingX.toInt()
            y = pendingY.toInt()
            wheel = pendingWheel.toInt()
            pendingX = 0f
            pendingY = 0f
            pendingWheel = 0f
        }
        sender.post {
            sendMotion(x, y, wheel)
            sendMouse(button, 0, 0, 0)
            sendMouse(0, 0, 0, 0)
        }
    }

    /** Relative movement in mouse and wheel steps. Movement is merged while the sender is busy. */
    fun move(x: Float, y: Float, wheel: Float) {
        if (active == null) return
        onInput()
        synchronized(motionLock) {
            pendingX += x
            pendingY += y
            pendingWheel += wheel
            if (motionQueued) return
            motionQueued = true
        }
        sender.post(sendMotion)
    }

    fun releaseAll() {
        if (active == null) return
        val host = active
        sender.post {
            keyboardReport.fill(0)
            mouseReport.fill(0)
            send(host, HidReports.KEYBOARD_ID, keyboardReport)
            send(host, HidReports.MOUSE_ID, mouseReport)
        }
    }

    private fun sendMotion(x: Int, y: Int, wheel: Int) {
        var restX = x
        var restY = y
        var restWheel = wheel
        while (restX != 0 || restY != 0 || restWheel != 0) {
            val stepX = restX.coerceIn(-127, 127)
            val stepY = restY.coerceIn(-127, 127)
            val stepWheel = restWheel.coerceIn(-127, 127)
            sendMouse(0, stepX, stepY, stepWheel)
            restX -= stepX
            restY -= stepY
            restWheel -= stepWheel
        }
    }

    private fun sendKeyboard(modifiers: Int, usage: Int) {
        keyboardReport[0] = modifiers.toByte()
        keyboardReport[2] = usage.toByte()
        send(active, HidReports.KEYBOARD_ID, keyboardReport)
    }

    private fun sendMouse(buttons: Int, x: Int, y: Int, wheel: Int) {
        mouseReport[0] = buttons.toByte()
        mouseReport[1] = x.toByte()
        mouseReport[2] = y.toByte()
        mouseReport[3] = wheel.toByte()
        send(active, HidReports.MOUSE_ID, mouseReport)
    }

    private fun send(host: BluetoothDevice?, id: Int, report: ByteArray) {
        lastReport = SystemClock.uptimeMillis()
        // sendReport copies the bytes into its IPC call before returning, so the buffers can be reused.
        if (host != null && hid?.sendReport(host, id, report) == false) {
            main.removeCallbacks(checkConnection)
            main.post(checkConnection)
        }
    }
}
