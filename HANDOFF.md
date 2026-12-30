# Handoff

Snapshot: 2026-12-30. **Touchpad and keyboard input did not work on the user's phone up to `681d7dd`.** The fix in `8205068` works on that phone with a MacBook as the host, including typing, but the user finds it slow. The iPad is not yet confirmed.

## State

- Implemented: portrait UI (approved by the user on a phone), Bluetooth permissions, HID registration, pairing, host selection, extra keys with modifiers, pointer movement, tap and button clicks, two-finger scrolling, text from the system IME, one-shot Fn (1–9, 0, Q, W become F1–F12).
- Not implemented: drag, middle click, key repeat, a modifier pressed alone, modifiers with mouse clicks, settings, committed unit tests, Gradle Wrapper.
- `HidConnection` is a process-wide object, so rotation keeps the connection. Android unregisters HID apps in the background unless they run a foreground service, so `HidService` runs while a host is connected. Its notification has a Disconnect button, and swiping the app away also disconnects. After an unregistration, returning to the app registers again and reconnects to the selected host. The selection is not saved across process restarts.
- `HostInputView` asks for the visible-password input type so keyboards commit letter by letter. The cost is no autocorrect, suggestions or glide typing. If a keyboard composes anyway, the text is sent only when committed.
- Text is mapped for a US host layout. Characters without a key (emoji, accents) are skipped and the user is told.
- `HidConnection` waits 1.5 seconds for Android to confirm registration, then drops any leftover registration of its own and retries, up to 5 times. It ignores the result of `registerApp()`, see the input bug below. After that it shows "Unavailable" and the next start uses a new service connection.
- On resume and after a failed report, `HidConnection` asks Android whether the host is really connected and registers again if not.
- The user wants no unneeded buttons. Caps Lock and Insert were removed on purpose; Shift stays for combinations such as Shift+Tab and Shift+arrows.
- The keyboard icon in the header is an input mode menu; Keyboard is the only mode for now, as the user asked, and choosing it opens the IME. The IME is closed with Back.
- Input goes only to a host chosen in the dialog or one that connects during the 120-second pairing window. Another host that connects by itself receives nothing until the user taps the "Use <name>" button.

## Verification

- Temporary Robolectric tests with a fake `BluetoothHidDevice` (not committed) passed: descriptor sizes, key, mouse and scroll reports, ordering, host switching, rotation, re-registration, pairing timeout, Bluetooth off, IME commits, composition, deletion, Enter, and all printable ASCII.
- The user's phone registered and connected to a host (reported by the user, build `bbb88b8`). Phone model, Android version and host are not recorded, and individual functions were not reported.
- **Not verified on hardware:** IME text with any real keyboard app, and long pasted text (5 ms gap between keys, `KEY_GAP_MS`).
- Portrait was also rendered from 320x569 to 411x891 dp, with and without a simulated IME, at normal and 1.3x font size: no clipped labels.

## Input bug: fixed with a Mac host, iPad pending

Phone: Redmi 10 (`selene`, 21061119AG), Android 13, MIUI 14.0.7.0.TKUMIXM. The failure was logged with an iPad as the host.

**Cause** (from logcat of the failing app and the phone's own `framework-bluetooth.jar`): on this Android 13 build `BluetoothHidDevice.registerApp()` always returns `false`; it stores the result in one variable and returns another. The registration itself succeeds. The retry added in `7d151a4` read `false` as a refusal and called `unregisterApp()` a few milliseconds later, about every 0.7 seconds (121 times in the log). The iPad connected in between, so Android handled it as a HID host connection and dropped it (`bta_hh_sdp_cmpl: SDP failed for incoming conn`).

`connect`, `disconnect`, `sendReport`, `replyReport`, `reportError` and `unregisterApp` return their real result in the same file.

**Fix:** ignore the return value, wait for `onAppStatusChanged`, and unregister only when no answer comes.

**Verified** (2026-12-30, CI build of `8205068`, MacBook host): one registration, no self-unregistration, both HID channels opened, macOS lists the phone as keyboard and mouse and had received 535 reports, the latest a pointer event.

The user also typed a message on the MacBook with Gboard on the phone (reported by the user).

**Not verified:** clicks and scrolling individually, reconnecting after the app was in the background, and the iPad.

## Known issues

- **Unregistering while connected can block HID until Bluetooth restarts** (seen on the user's phone with `8205068`): after switching apps, the Bluetooth stack logged `BT-HD deregistering in progress` for every retry and the app showed "Unavailable". `HidService` avoids it by staying until the host is disconnected; not yet verified on the phone. Force-stopping the app while connected may still trigger it.

- **Typing is slow** (reported by the user, MacBook host, Gboard). Cause unknown. Seen in logcat: 5 seconds after connecting, Android put the link into sniff (power saving) mode, and it set sniff subrating with a maximum latency of 0x168 slots (225 ms). The iPad was connected to the phone at the same time. Neither is proven to be the cause.

- **Intermittent "Unavailable"** was reported on the user's phone with build `734998a` or older. The likely cause is the `registerApp()` return value described above; confirm on the phone.

Found by reading the code; not reproduced on a device.

- **Caps Lock on the host** inverts letter case; the app does not read the host's LED state.

## Next steps

Portrait comes first, as the user asked (2026-12-30). Landscape will get a different design later; leave its current layout alone until then.

1. Find the cause of the slow typing, then confirm reconnecting and the iPad, before adding features.
2. Have the user try typing, Enter, Backspace, Ctrl+C and symbols on the host, and tune `POINTER_SPEED` and `SCROLL_STEP_DP` from feedback.
3. Then choose the next feature with the user, for example drag or a modifier pressed alone.

## Open decisions

Update button: postponed by the user. Idea so far: an "Update HIDBT" entry in the keyboard icon's menu that opens the latest GitHub Release APK in the browser, without `INTERNET` permission. It needs a fixed signing key in GitHub Secrets and public releases.

License, release signing and the test device/host list.
