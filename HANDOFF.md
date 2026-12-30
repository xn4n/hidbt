# Handoff

Snapshot: 2026-12-30, after adding the swipeable key panel.

## State

- Implemented: system IME through a hidden editor, touchpad gesture detection, click buttons, three rows of extra keys that swipe sideways, sticky Ctrl/Alt/Super/Shift, pressed-key color, portrait and landscape layouts.
- Not implemented: Bluetooth permissions, HID registration, pairing, reports, IME-to-HID translation, drag, settings, unit tests, Gradle Wrapper.
- Events end in `MainActivity.showStatus()`, which only remembers the last event. The header always reads "Disconnected".
- CI builds the debug APK on every push to `main` (artifact `hidbt-debug`). There are no unit tests, so the test task checks nothing yet.
- Key combinations, press color, swiping and layouts (phone, landscape, tablet) were checked with temporary Robolectric tests, not committed.
- The user installed the build before the key panel on a phone and was happy with it apart from missing press feedback and the long menu. The key panel has not been tried on a device.
- Portrait was also rendered from 320x569 to 411x891 dp, with and without a simulated IME, at normal and 1.3x font size: no clipped labels.

## Known issues

Found by reading the code; not reproduced on a device.

- **Android 9–10 keyboard toggle.** Below API 30 the label never changes, and after closing the IME with Back the next tap hides instead of showing.
- **IME text handling is not ready for HID.** `TextWatcher` fires during composition, which also clears modifiers early. Backspace in an empty editor produces no event. Typed text accumulates in the hidden editor. The planned `InputConnection` adapter should resolve all three.

## Next steps

The user wants portrait finished first (2026-12-30). Landscape will get a different design later; leave its current layout alone until then.

1. Install the new debug APK; check press color, swiping, typing, and show/hide in portrait, and confirm the issues above.
2. Start v0.1.0 in the project plan: Bluetooth permissions, `BluetoothHidDevice` registration, pairing, then one key press/release and pointer movement on a real host. Check early that the test phone exposes the HID Device profile, since some firmware does not.

## Open decisions

License, release signing and the test device/host list.
