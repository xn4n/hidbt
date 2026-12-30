# Handoff

Snapshot: 2026-12-30, code reviewed at `b188cd6`.

## State

- Implemented: system IME through a hidden editor, touchpad gesture detection, click buttons, sticky Ctrl/Alt/Super, overflow menu (Shift, navigation, F1–F12), portrait and landscape layouts.
- Not implemented: Bluetooth permissions, HID registration, pairing, reports, IME-to-HID translation, drag, settings, unit tests, Gradle Wrapper.
- Events end in `MainActivity.showStatus()`, which only remembers the last event. The header always reads "Disconnected".
- **`main` does not compile and CI has never passed**, so no APK has been published.

## Blockers

1. **CI checkout.** `actions/checkout@v4` fails with `mismatched algorithms: client sha1; server sha256` because this repository uses SHA-256. Change it to `@v6` (support was added in v6.0.3). `fetch-depth: 0` does not help.
2. **Compile errors** at `MainActivity.kt` lines 54, 74 and 244. The Activity fields `background` and `foreground` are shadowed by `View` properties inside `apply`. Rename the fields, for example to `colorBg` and `colorFg`, and update their uses at lines 54, 74, 221 and 244. Leave `background = null` and `background = rounded(...)` alone; those are the view's property.

Verified: with only fix 2 applied to a scratch copy, `lintDebug testDebugUnitTest assembleDebug assembleRelease` passed on Gradle 8.9 (JDK 21), with lint warnings only. There are no unit tests, so that task checks nothing yet. Not verified: fix 1 on GitHub Actions, or running on any device.

## Known issues

Found by reading the code; not reproduced on a device.

- **Modifiers cannot combine with overflow keys.** Opening the "⋯" menu takes window focus, and `onWindowFocusChanged(false)` clears the modifiers. Alt+F4, Ctrl+Home and Shift+F10 are therefore impossible.
- **Shift has no visible state.** It is only in the overflow menu and `showStatus()` displays nothing.
- **Android 9–10 keyboard toggle.** Below API 30 the label never changes, and after closing the IME with Back the next tap hides instead of showing.
- **IME text handling is not ready for HID.** `TextWatcher` fires during composition, which also clears modifiers early. Backspace in an empty editor produces no event. Typed text accumulates in the hidden editor. The planned `InputConnection` adapter should resolve all three.

## Next steps

1. Fix both blockers and get a green CI run with a debug APK.
2. Install it on a phone; check typing, show/hide, shortcuts and rotation, and confirm the issues above.
3. Fix the modifier and overflow issue.
4. Start v0.1.0 in the project plan: Bluetooth permissions, `BluetoothHidDevice` registration, pairing, then one key press/release and pointer movement on a real host. Check early that the test phone exposes the HID Device profile, since some firmware does not.

## Open decisions

License, release signing and the test device/host list.
