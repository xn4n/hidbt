# AGENTS.md

Guidance for coding agents working on HIDBT. Current state and next steps are in [HANDOFF.md](HANDOFF.md); scope, architecture and milestones are in [docs/PROJECT_PLAN.md](docs/PROJECT_PLAN.md).

## Project

Native Android app (Kotlin, `com.ai2sh.hidbt`, min SDK 28, target SDK 35) that turns a phone into a Bluetooth Classic HID keyboard and touchpad. Extra keys, touchpad input and text committed by the IME are sent to the host.

| Path | Contents |
| --- | --- |
| `app/src/main/java/com/ai2sh/hidbt/MainActivity.kt` | Layout, modifiers, device dialog |
| `app/src/main/java/com/ai2sh/hidbt/core/bluetooth/HidConnection.kt` | Process-wide HID registration, host selection, report sending |
| `app/src/main/java/com/ai2sh/hidbt/core/hid/HidReports.kt` | HID descriptor, report sizes, key usage codes, US layout |
| `app/src/main/java/com/ai2sh/hidbt/ui/HostInputView.kt` | Receives system IME input |
| `app/src/main/java/com/ai2sh/hidbt/ui/TouchpadView.kt` | Touch gestures |
| `.github/workflows/build.yml` | CI: lint, unit tests, debug APK |

## Build and check

Toolchain: JDK 17, Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21, Android SDK 35. There is no Gradle Wrapper yet, so use an installed Gradle 8.9 with `ANDROID_HOME` set:

```bash
gradle --no-daemon lintDebug testDebugUnitTest assembleDebug
```

- Run this before pushing Kotlin, Gradle or manifest changes. If you cannot, say that the change was not compiled.
- CI runs only on pushes to `main`, on pull requests, and manually.
- The repository uses Git's SHA-256 object format. Tools that assume SHA-1 fail; `actions/checkout` needs v6.0.3 or later.

## Rules

- No Flutter, React Native, WebView or JavaScript runtime. No JNI/NDK unless profiling shows a need.
- Typing uses the system IME; do not build an imitation keyboard. The touchpad is a Custom View. Compose is only for settings and device management.
- Privacy: no `INTERNET` permission, analytics, ads or accounts. Never log or store typed text.
- Never forward provisional IME composition, and never silently send a wrong character to the host.
- Release all keys and buttons on disconnect, cancellation, focus loss and layout changes.
- Keep Bluetooth transport independent of the UI. Rotation recreates `MainActivity`, so a connection must not be owned by it.
- Avoid allocations in touch and draw paths.
- Inside `View.apply { }`, `background` and `foreground` mean the view's own properties. Do not give Activity fields those names.
- Do not claim host or device compatibility that was not tested on real hardware.
- Never commit keystores or signing secrets.

## Handoff

Update `HANDOFF.md` when you finish work that changes the state, known issues or next steps. Keep it a snapshot, not a log, and separate what was verified from what was not.
