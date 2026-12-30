# Handoff

Snapshot: 2026-12-30, Bluetooth HID proof of concept added; never connected to a real host.

## State

- Implemented: portrait UI (approved by the user on a phone), Bluetooth permissions, HID registration, pairing, host selection, extra keys with modifiers, pointer movement, tap and button clicks, two-finger scrolling.
- Not implemented: sending text typed with the system IME, drag, middle click, key repeat, a modifier pressed alone, modifiers with mouse clicks, settings, committed unit tests, Gradle Wrapper.
- `HidConnection` is a process-wide object, so rotation keeps the connection. Android unregisters HID apps in the background; returning to the app registers again and reconnects to the selected host. The selection is not saved across process restarts.
- Input goes only to a host chosen in the dialog or one that connects during the 120-second pairing window. Another host that connects by itself receives nothing.

## Verification

- Temporary Robolectric tests with a fake `BluetoothHidDevice` (not committed) passed: descriptor sizes, key, mouse and scroll reports, ordering, host switching, rotation, re-registration, pairing timeout, Bluetooth off.
- **Not verified:** everything that needs real Bluetooth, including whether the user's phone supports the HID Device profile. Phone model, Android version and host are not recorded.
- Portrait was also rendered from 320x569 to 411x891 dp, with and without a simulated IME, at normal and 1.3x font size: no clipped labels.

## Known issues

Found by reading the code; not reproduced on a device.

- **Android 9–10 keyboard toggle.** Below API 30 the label never changes, and after closing the IME with Back the next tap hides instead of showing.
- **IME text handling is not ready for HID.** `TextWatcher` fires during composition, which also clears modifiers early. Backspace in an empty editor produces no event. Typed text accumulates in the hidden editor. The planned `InputConnection` adapter should resolve all three.

## Next steps

Portrait comes first, as the user asked (2026-12-30). Landscape will get a different design later; leave its current layout alone until then.

1. Test on the user's phone and a host: does it register (the button must not say "Unavailable"), pair, send Esc and move the pointer? Tune `POINTER_SPEED` and `SCROLL_STEP_DP` from feedback.
2. Send IME text through an `InputConnection` adapter (v0.2.0 in the project plan).

## Open decisions

License, release signing and the test device/host list.
