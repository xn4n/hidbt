# Handoff

Snapshot: 2026-12-30, portrait UI approved by the user.

## State

- Implemented: system IME through a hidden editor, touchpad gesture detection, click buttons, three rows of extra keys that swipe sideways, sticky Ctrl/Alt/Super/Shift, pressed-key color, portrait and landscape layouts.
- Not implemented: Bluetooth permissions, HID registration, pairing, reports, IME-to-HID translation, drag, settings, unit tests, Gradle Wrapper.
- Events end in `MainActivity.showStatus()`, which only remembers the last event. The header always reads "Disconnected".
- CI builds the debug APK on every push to `main` (artifact `hidbt-debug`). There are no unit tests, so the test task checks nothing yet.
- Key combinations, press color, swiping and layouts (phone, landscape, tablet) were checked with temporary Robolectric tests, not committed.
- The user installed the portrait build with the key panel (`4210421`) on a phone and approved it. Phone model and Android version are not recorded; individual behaviors were not reported one by one.
- Each CI build is signed with a different debug key, so the old app must be uninstalled before installing a new APK.
- Portrait was also rendered from 320x569 to 411x891 dp, with and without a simulated IME, at normal and 1.3x font size: no clipped labels.

## Known issues

Found by reading the code; not reproduced on a device.

- **Android 9–10 keyboard toggle.** Below API 30 the label never changes, and after closing the IME with Back the next tap hides instead of showing.
- **IME text handling is not ready for HID.** `TextWatcher` fires during composition, which also clears modifiers early. Backspace in an empty editor produces no event. Typed text accumulates in the hidden editor. The planned `InputConnection` adapter should resolve all three.

## Next steps

Portrait comes first, as the user asked (2026-12-30). Landscape will get a different design later; leave its current layout alone until then.

1. Start v0.1.0 in the project plan: Bluetooth permissions, `BluetoothHidDevice` registration, pairing, then one key press/release and pointer movement on a real host. Check early that the test phone exposes the HID Device profile, since some firmware does not.

## Open decisions

License, release signing and the test device/host list.
