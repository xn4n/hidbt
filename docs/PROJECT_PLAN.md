# HIDBT — Project Plan

Status: Bluetooth HID proof of concept implemented; physical testing pending

## 1. Mission and goals

Replace dedicated wireless input peripherals with a lightweight Android application. HIDBT is not tied to iPadOS: any compatible Bluetooth HID host is a potential target.

The first stable release must provide a fullscreen keyboard and touchpad. Gamepad and joystick support will be developed only after the core is validated.

## 2. Scope

- P0: Bluetooth HID registration, pairing, host selection, connection state, connect/disconnect, system IME keyboard in portrait and landscape, IME-to-HID text translation, modifiers, simultaneous touches, pointer movement, mouse buttons, scrolling and dragging.
- P1: function keys, key repeat, reconnect while active, sensitivity, haptics, light/dark themes and host-specific shortcut labels.
- Future: generic gamepad descriptor, dual analog sticks, D-pad, ABXY, shoulder buttons, triggers, deadzones, custom mapping and consumer/media controls.
- Non-goals: Wi-Fi transport, cloud backend, remote desktop, receiver applications, root and jailbreak.

## 3. Technical decisions

| Component | Choice |
| --- | --- |
| Application ID / namespace | com.ai2sh.hidbt |
| Minimum SDK | API 28 |
| Language | Kotlin, native Android SDK |
| Input UI | Android system IME, native shortcut Views, Custom View / Canvas touchpad, MotionEvent |
| Secondary UI | Jetpack Compose, Material 3 |
| Architecture | Modular single app, MVVM, StateFlow |
| Preferences | DataStore |
| Bluetooth | Android BluetoothHidDevice, Classic HID |
| Build | Gradle Kotlin DSL, Gradle Wrapper |
| CI | GitHub Actions |
| Distribution | Debug artifacts, signed release APK |

Select mutually compatible SDK, AGP, Kotlin, Gradle and JDK versions at implementation time and pin them in the repository.

## 4. Architecture

    Keyboard UI / Touchpad UI / Future Gamepad UI
                       |
                  Input engine
                       |
                 HID report encoder
                       |
                Bluetooth HID core
                       |
                 Bluetooth HID host

Keep the transport independent of UI. Register a composite keyboard/mouse descriptor with the combo subclass where supported. Use a single active host for the MVP. Retain separate state for keys, modifiers, mouse buttons and future gamepad axes.

Proposed report IDs: 0x01 keyboard, 0x02 mouse, 0x03 future gamepad, 0x04 optional consumer control. IDs are local design choices. Implement report and boot protocol handling as appropriate; validate descriptor/report lengths and host behavior. Adding gamepad capabilities may require re-registration or re-pairing.

### Performance-first implementation

- Use Kotlin on ART and direct Android SDK APIs. No Flutter, React Native, WebView or JavaScript runtime.
- Use the selected Android system IME for normal typing. Render touchpad and future gamepad with native Custom Views and Canvas; use native controls for shortcuts. An extended raw-key keyboard is optional, subject to demand. Use Compose for future settings and device management.
- Process MotionEvent pointer IDs directly, including cancellation and simultaneous touches. Avoid allocations and unnecessary recompositions on the input hot path.
- Use bounded, serialized report dispatch off the UI thread where profiling warrants it. Preserve key/button transitions and ordering; coalesce relative pointer movement only when safe, retaining accumulated deltas.
- Reuse report buffers only when ownership and API copying semantics make it safe; never mutate an in-flight report.
- Use R8 for release optimization and evaluate Baseline Profiles with measurements.
- Avoid JNI/NDK (C++ or Rust) unless profiling demonstrates a concrete bottleneck. Kotlin is chosen for direct SDK access and maintainability, not a claim that it is inherently faster than Java.
- Provide accessibility semantics for custom-drawn controls and test touch targets across screen sizes.

### Proposed source layout

    app/src/main/java/com/ai2sh/hidbt/
      MainActivity.kt
      core/bluetooth/
      core/hid/
      core/input/
      core/connection/
      feature/keyboard/
      feature/touchpad/
      feature/devices/
      feature/settings/
      data/preferences/
      ui/components/
      ui/theme/

Add feature/gamepad only when the expansion begins.

## 5. User experience

Default Native Mode: real Android system keyboard, native touchpad above it in portrait, adaptive touchpad/control layout in landscape, and three compact rows of extra keys (Esc, Tab, modifiers, navigation and Fn, which turns number keys into function keys). Hiding the IME expands the touchpad. No imitation keyboard is needed.

- Use a focused editor and standard Android IME APIs. The UX prototype uses an attached, visually hidden local editor; final HID input requires an explicit InputConnection adapter for committed text, composing text, deletion and editor actions. Do not forward provisional composition or duplicate corrected text. No persistent text storage or keystroke logs.
- Map supported characters using the selected host keyboard layout; standard HID is not a Unicode text protocol. Emoji, arbitrary Unicode, autocorrect and complex composition are not guaranteed. Test ASCII first, then expand supported layouts. Never silently send incorrect replacement characters.
- Sticky modifiers must apply to the next appropriate committed key only, with explicit release/cancellation. Raw Ctrl/Alt/Super combinations, held keys and function keys use direct HID reports. An optional extended keyboard may be added if necessary for raw key down/up or gaming.
- Respect auto-rotate and IME insets, system navigation and cutouts. Do not force immersive mode while the IME is visible. Request non-fullscreen IME mode in landscape; actual IME height and extract UI behavior depend on the installed keyboard. Provide an input mode menu that opens the IME (Keyboard is the only mode at first) and verify small landscape screens.
- Keep touchpad interactions and shortcut buttons from stealing editor focus. Touchpad translates relative pointer motion, clicks and scrolling to standard HID mouse reports, not native precision-trackpad gestures. Drag and sensitivity are later milestones.
- Select and disconnect hosts explicitly. Preserve connection and selected host across rotation when the HID lifecycle allows; release active input before layout changes. Test cancellation, focus loss, backgrounding and reconnect.
- Test Gboard and at least one other IME, portrait and landscape on phones and tablets. Use accessible native controls and avoid clipped labels.

## 6. Development milestones

### v0.0.1 — Initialization
- [ ] Initialize Android project and Gradle Wrapper.
- [ ] Set application ID, namespace and minimum SDK.
- [ ] Configure GitHub Actions lint, unit test, assembleDebug and APK artifact upload.
- [ ] Install first debug APK on physical Android device.

### v0.1.0 — HID proof of concept
- [ ] Handle runtime Bluetooth permissions and unsupported HID profiles.
- [ ] Register keyboard/mouse composite descriptor and handle lifecycle callbacks.
- [ ] Pair and connect to selected host.
- [ ] Verify first key press/release and pointer movement on physical host.

### v0.2.0 — Keyboard
- [ ] Real system IME and adaptive keyboard/touchpad layout; validate show/hide and focus retention.
- [ ] Implement and test IME-to-HID commit/deletion translation; keep composition local until commit.
- [ ] Multi-touch, modifier combinations and key release/cancellation.
- [ ] Function keys, arrows and key repeat.
- [ ] Validate shortcuts and host keyboard layout behavior.

### v0.3.0 — Touchpad
- [ ] Native MotionEvent processing, relative pointer movement and sensitivity.
- [ ] Mouse buttons, tap, scrolling and dragging.
- [ ] Switch keyboard/touchpad without reconnecting where supported.
- [ ] Validate gesture cancellation and button release.

### v0.4.0 — Compatibility and stability
- [ ] Test Windows, Linux, macOS, Android and iPadOS where hardware is available.
- [ ] Record Android model, OS, host OS, pairing and input results.
- [ ] Test Bluetooth disable/enable, disconnect, reconnect, foreground/background and interruptions.
- [ ] Prevent stuck input and unintended events.
- [ ] Add optional haptics and theme preferences.

### v1.0.0 — Stable release
- [ ] Meet keyboard and touchpad acceptance criteria.
- [ ] Review permissions, dependencies and privacy.
- [ ] Build signed APK in GitHub Actions; protect signing secrets and keep secure backup.
- [ ] Publish release notes, installation instructions and tested compatibility matrix.

### v1.1.0+ — Gamepad expansion
- [ ] Evaluate generic HID gamepad support per host before promising compatibility.
- [ ] Implement sticks, D-pad, buttons, triggers and deadzones.
- [ ] Validate descriptor changes, re-pairing and simultaneous controls.
- [ ] Test actual games and document limitations (especially consoles).

## 7. Browser-only workflow

Edit source via GitHub web editor or optional Codespaces. Commit changes, trigger GitHub Actions, download APK artifacts and sideload on Android. Local Android Studio, Java SDK and USB debugging are not required. CI requires internet and is subject to account quotas; runtime is offline. Physical Bluetooth testing cannot be replaced by CI.

## 8. Security and privacy

No INTERNET permission, analytics, advertising, accounts or persistent keystroke logs. Request only necessary Bluetooth permissions. Handle Android-version-specific permissions and allow the user to choose and disconnect the host. Use least-privilege CI permissions, pinned dependencies/actions and protected release-signing secrets. Do not commit private keys.

## 9. Acceptance criteria

- Android is recognized as a keyboard and mouse by at least one physically tested compatible host; publish actual host coverage rather than claim universal compatibility.
- Keyboard types characters, supports simultaneous modifiers and releases all keys correctly.
- Touchpad moves pointer, clicks, scrolls and drags reliably.
- Both modes work offline, without a receiver app, root or jailbreak.
- Native Mode fits supported portrait and landscape screens, with the real IME, usable touchpad and shortcut controls, and safe rotation.
- Disconnect, cancellation and mode switches do not leave stuck input in reproducible tests.
- CI successfully produces an installable APK; release builds use a consistent signing identity.

Provisional optimization targets: under 1 ms local input processing, under 30 ms end-to-end input latency, under 10 MB optimized APK, 60–120 FPS on capable devices, and under 5 seconds reconnect under favorable conditions. Measure latency distributions on physical devices and distinguish local processing from Bluetooth and host latency. These are aspirational, not measured guarantees.

## 10. Risks and open decisions

- Android firmware may not expose the HID Device profile even on API 28+.
- The OS may unregister HID when the app loses foreground status; foreground-only operation is the initial design.
- Bluetooth support alone does not imply host HID compatibility. Generic gamepads are not guaranteed to work with consoles or all games.
- Host keyboard layouts determine how usage codes translate to characters.
- Compatibility, latency and battery usage need real-device testing.
- License, final dependency versions, release signing policy and exact UI dimensions remain open.

## References

- Android Bluetooth HID Device API: https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice
- Android Bluetooth permissions: https://developer.android.com/develop/connectivity/bluetooth/bt-permissions
- GitHub Actions: https://docs.github.com/actions

Native Mode UI, CI and the Bluetooth HID proof of concept are committed. IME text is sent for US-layout hosts. Wider physical host testing remains pending.
