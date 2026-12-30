package com.ai2sh.hidbt.core.hid

/** HID report layout shared with the host. The keyboard and mouse IDs match the Bluetooth boot protocol. */
object HidReports {
    const val KEYBOARD_ID = 1
    const val MOUSE_ID = 2
    const val KEYBOARD_SIZE = 8 // modifiers, reserved, six keys
    const val MOUSE_SIZE = 4 // buttons, x, y, wheel

    const val BUTTON_LEFT = 1
    const val BUTTON_RIGHT = 2

    val modifierBits = mapOf("Ctrl" to 0x01, "Shift" to 0x02, "Alt" to 0x04, "Super" to 0x08)

    /** Usage codes from the HID Keyboard/Keypad page. */
    val keyUsages = mapOf(
        "Enter" to 0x28, "Esc" to 0x29, "Backspace" to 0x2A, "Tab" to 0x2B, "Home" to 0x4A,
        "Page Up" to 0x4B, "Delete" to 0x4C, "End" to 0x4D, "Page Down" to 0x4E,
        "Right arrow" to 0x4F, "Left arrow" to 0x50, "Down arrow" to 0x51, "Up arrow" to 0x52
    ) + (1..12).associate { "F$it" to 0x39 + it }

    private const val SHIFT = 0x02

    // Keys that type a character on a US layout, in usage order: 0x1E-0x27, 0x2D-0x31 and 0x33-0x38.
    private const val PLAIN = "1234567890-=[]\\;'`,./"
    private const val SHIFTED = "!@#$%^&*()_+{}|:\"~<>?"
    private val symbolUsages = (0x1E..0x27) + (0x2D..0x31) + (0x33..0x38)

    /** The key that types [char] on a host with a US layout, packed by [key], or 0 when there is none. */
    fun keyFor(char: Char): Int = when (char) {
        in 'a'..'z' -> key(0, 0x04 + (char - 'a'))
        in 'A'..'Z' -> key(SHIFT, 0x04 + (char - 'A'))
        '\n' -> key(0, 0x28)
        '\t' -> key(0, 0x2B)
        ' ' -> key(0, 0x2C)
        in PLAIN -> key(0, symbolUsages[PLAIN.indexOf(char)])
        in SHIFTED -> key(SHIFT, symbolUsages[SHIFTED.indexOf(char)])
        else -> 0
    }

    /** The character a packed [key] types on a US layout, or null for any other key. */
    fun charFor(key: Int): Char? = (' '..'~').firstOrNull { keyFor(it) == key }

    /** Packs modifiers and a usage code into one value. */
    fun key(modifiers: Int, usage: Int) = (modifiers shl 8) or usage

    val descriptor: ByteArray = intArrayOf(
        // Keyboard
        0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, KEYBOARD_ID,
        0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02, // modifiers
        0x75, 0x08, 0x95, 0x01, 0x81, 0x01, // reserved byte
        0x05, 0x08, 0x19, 0x01, 0x29, 0x05, 0x75, 0x01, 0x95, 0x05, 0x91, 0x02, // LEDs, sent by the host
        0x75, 0x03, 0x95, 0x01, 0x91, 0x01, // LED padding
        0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x15, 0x00, 0x25, 0x65, 0x75, 0x08, 0x95, 0x06, 0x81, 0x00, // keys
        0xC0,
        // Mouse
        0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, MOUSE_ID, 0x09, 0x01, 0xA1, 0x00,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x03, 0x81, 0x02, // buttons
        0x75, 0x05, 0x95, 0x01, 0x81, 0x01, // button padding
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06, // x, y, wheel
        0xC0, 0xC0
    ).map { it.toByte() }.toByteArray()
}
