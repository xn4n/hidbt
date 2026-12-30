# Handoff

Snapshot: 2026-12-30. Input works on the user's phone with a MacBook as the host. The iPad is not yet confirmed with these fixes.

## State

- Implemented: portrait UI (approved by the user on a phone), Bluetooth permissions, HID registration, pairing, host selection, extra keys with modifiers, pointer movement, tap and button clicks, two-finger scrolling, text from the system IME, one-shot Fn (1–9, 0, Q, W become F1–F12).
- In portrait, closing the system keyboard also hides the extra keys and the typed text, as the user asked: only the header, touchpad and click buttons stay. This needs Android 11 or later.
- `TypedTextView` (portrait only, directly above the system keyboard) shows the text just sent, in memory only. The user asked for a plain eye button to show or hide it; it starts visible and only that choice is saved. It empties 5 seconds after the last key, on Enter, on keys that can move the host's cursor, on disconnect and when leaving the app.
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

## Measured on the test phone

Taps and swipes were injected with adb; arrival was timed on the MacBook. Only real key events were counted, not keep-awake reports.

| Delay from key release to host, 120 Gboard letters about 0.3 s apart | Median | 90% within | Longest | Over 60 ms |
| --- | --- | --- | --- | --- |
| Keep-awake report every 50 ms (`ae03e42`) | 123 ms | 211 ms | 233 ms | 64% |
| Keep-awake report every 15 ms (`40b9e18`) | 14 ms | 22 ms | 42 ms | 0% |

A 0.15 s stroke of 29 dp moved the pointer about 9 px in `f0b31d7` and about 13 px in `b03ad0e`.

- Cause of the key delay: an idle link goes into sniff subrating, and reports then arrive in bunches on a grid of about 326 ms. `HidConnection` repeats the resting keyboard state every 15 ms until 10 seconds after the last input. 50 ms was not enough: some runs were fast and others were not, so judge changes here by several runs. The first key after a longer pause can still be late.
- Cause of the short strokes: movement was held back until the touch slop. It now starts after 2 dp and includes the held back part.
- Also working: 24 characters typed with Gboard arrived correctly, Super+S, 15 seconds on the home screen, 15 seconds with the screen off, Disconnect in the notification, and reconnecting after it.

**Not verified:** the iPad, clicks and scrolling individually, long periods in the background or with the screen off, battery use, and hosts that go to sleep.

## Known issues

- **Unregistering while connected can block HID until Bluetooth restarts** (seen with `8205068`): the Bluetooth stack logs `BT-HD deregistering in progress` for every retry and the app shows "Unavailable". `HidService` avoids it by running until the host is disconnected. Updating the app while connected triggers it (reproduced 2026-12-30); disconnecting in the app first avoids it. Force-stopping or uninstalling while connected may trigger it too. To recover, turn Bluetooth off and on.
- **The phone does not report a HID disconnect that the app requested** (seen with `f0b31d7`). `HidConnection` therefore watches `ACTION_ACL_DISCONNECTED` and registers again when no HID notice comes within 0.5 seconds.
- **Changing from an APK built before the fixed signing key** (2026-12-30) needs one uninstall. See [docs/BUILD.md](docs/BUILD.md).
- **Caps Lock on the host** inverts letter case; the app does not read the host's LED state. Found by reading the code.

## Next steps

Portrait comes first, as the user asked (2026-12-30). Landscape will get a different design later; leave its current layout alone until then.

1. Have the user confirm that typing and the pointer feel right, then test the iPad.
2. Have the user try typing, Enter, Backspace, Ctrl+C and symbols on the host, and tune `POINTER_SPEED` and `SCROLL_STEP_DP` from feedback.
3. Then choose the next feature with the user, for example drag or a modifier pressed alone.

## Open decisions

Update button: postponed by the user. Idea so far: an "Update HIDBT" entry in the keyboard icon's menu that opens the latest GitHub Release APK in the browser, without `INTERNET` permission. The fixed signing key it needs exists now; public releases do not.

License and the test device/host list.
