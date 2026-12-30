# Handoff

Snapshot: 2026-12-30, code at `0b0905c`.

## State

- Implemented: system IME through a hidden editor, touchpad gesture detection, click buttons, sticky Ctrl/Alt/Super, overflow menu (Shift, navigation, F1–F12), portrait and landscape layouts.
- Not implemented: Bluetooth permissions, HID registration, pairing, reports, IME-to-HID translation, drag, settings, unit tests, Gradle Wrapper.
- Events end in `MainActivity.showStatus()`, which only remembers the last event. The header always reads "Disconnected".
- CI passes on `main` at `0b0905c`; the debug APK is the `hidbt-debug` artifact of that run. There are no unit tests, so the test task checks nothing yet.
- The app has not been run on any device.

## Known issues

Found by reading the code; not reproduced on a device.

- **Modifiers cannot combine with overflow keys.** Opening the "⋯" menu takes window focus, and `onWindowFocusChanged(false)` clears the modifiers. Alt+F4, Ctrl+Home and Shift+F10 are therefore impossible.
- **Shift has no visible state.** It is only in the overflow menu and `showStatus()` displays nothing.
- **Android 9–10 keyboard toggle.** Below API 30 the label never changes, and after closing the IME with Back the next tap hides instead of showing.
- **IME text handling is not ready for HID.** `TextWatcher` fires during composition, which also clears modifiers early. Backspace in an empty editor produces no event. Typed text accumulates in the hidden editor. The planned `InputConnection` adapter should resolve all three.

## Next steps

1. Install the debug APK on a phone; check typing, show/hide, shortcuts and rotation, and confirm the issues above.
2. Fix the modifier and overflow issue.
3. Start v0.1.0 in the project plan: Bluetooth permissions, `BluetoothHidDevice` registration, pairing, then one key press/release and pointer movement on a real host. Check early that the test phone exposes the HID Device profile, since some firmware does not.

## Open decisions

License, release signing and the test device/host list.
