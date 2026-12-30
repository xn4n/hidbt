# Handoff

Snapshot: 2026-12-30, connection recovery reworked after the user reported lost input.

## State

- Implemented: portrait UI (approved by the user on a phone), Bluetooth permissions, HID registration, pairing, host selection, extra keys with modifiers, pointer movement, tap and button clicks, two-finger scrolling, text from the system IME, one-shot Fn (1–9, 0, Q, W become F1–F12).
- Not implemented: drag, middle click, key repeat, a modifier pressed alone, modifiers with mouse clicks, settings, committed unit tests, Gradle Wrapper.
- `HidConnection` is a process-wide object, so rotation keeps the connection. Android unregisters HID apps in the background; returning to the app registers again and reconnects to the selected host. The selection is not saved across process restarts.
- `HostInputView` asks for the visible-password input type so keyboards commit letter by letter. The cost is no autocorrect, suggestions or glide typing. If a keyboard composes anyway, the text is sent only when committed.
- Text is mapped for a US host layout. Characters without a key (emoji, accents) are skipped and the user is told.
- `HidConnection` retries registration up to 10 times, about 7 seconds, and first drops any leftover registration of its own. After that it shows "Unavailable" and the next start uses a new service connection.
- On resume and after a failed report, `HidConnection` asks Android whether the host is really connected and registers again if not.
- The user wants no unneeded buttons. Caps Lock and Insert were removed on purpose; Shift stays for combinations such as Shift+Tab and Shift+arrows.
- The keyboard icon in the header is an input mode menu; Keyboard is the only mode for now, as the user asked, and choosing it opens the IME. The IME is closed with Back.
- Input goes only to a host chosen in the dialog or one that connects during the 120-second pairing window. Another host that connects by itself receives nothing until the user taps the "Use <name>" button.

## Verification

- Temporary Robolectric tests with a fake `BluetoothHidDevice` (not committed) passed: descriptor sizes, key, mouse and scroll reports, ordering, host switching, rotation, re-registration, pairing timeout, Bluetooth off, IME commits, composition, deletion, Enter, and all printable ASCII.
- The user's phone registered and connected to a host (reported by the user, build `bbb88b8`). Phone model, Android version and host are not recorded, and individual functions were not reported.
- **Not verified on hardware:** IME text with any real keyboard app, and long pasted text (5 ms gap between keys, `KEY_GAP_MS`).
- Portrait was also rendered from 320x569 to 411x891 dp, with and without a simulated IME, at normal and 1.3x font size: no clipped labels.

## Known issues

- **Touchpad and keyboard stopped working** on the user's phone with build `7d151a4`. The cause is not confirmed. Fixed since, on suspicion: stale connections after a missed notice, a self-connected host being ignored silently, and late service answers replacing a working connection. Needs confirmation on the phone.
- **Intermittent "Unavailable"** was reported on the user's phone with build `734998a` or older. The likely cause is that one refused registration was treated as final; the retry is tested only with a fake service, so confirm it on the phone.

Found by reading the code; not reproduced on a device.

- **Caps Lock on the host** inverts letter case; the app does not read the host's LED state.

## Next steps

Portrait comes first, as the user asked (2026-12-30). Landscape will get a different design later; leave its current layout alone until then.

1. Have the user try typing, Enter, Backspace, Ctrl+C and symbols on the host, and tune `POINTER_SPEED` and `SCROLL_STEP_DP` from feedback.
2. Then choose the next feature with the user, for example drag or a modifier pressed alone.

## Open decisions

Update button: postponed by the user. Idea so far: an "Update HIDBT" entry in the keyboard icon's menu that opens the latest GitHub Release APK in the browser, without `INTERNET` permission. It needs a fixed signing key in GitHub Secrets and public releases.

License, release signing and the test device/host list.
