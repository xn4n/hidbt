# HIDBT

**One device. Multiple controls. Just Bluetooth.**

HIDBT is a planned native Android application that transforms a compatible Android device into a wireless Bluetooth HID keyboard, mouse/touchpad, and eventually a game controller for compatible hosts.

## Goals

- Actual Android system keyboard (Gboard, Samsung Keyboard or other installed IME) with a touchpad above it and compact modifier shortcuts.
- Touchpad with pointer movement, mouse buttons, scrolling and dragging.
- Native Bluetooth connectivity without a receiver app on the host.
- Support compatible Windows, Linux, macOS, Android, iOS, iPadOS and TV hosts, subject to physical testing.
- Offline operation: no account, backend, ads, telemetry or keystroke logging.
- Browser-based development and APK builds via GitHub Actions, without installing Android development tools locally.
- Extensible HID architecture for future gamepad and joystick support.

## Project identity

| Property | Value |
| --- | --- |
| Application | HIDBT |
| Application ID / namespace | `com.ai2sh.hidbt` |
| Platform | Android |
| Minimum SDK | API 28 (Android 9) |
| Transport | Bluetooth Classic HID |
| Stack | Native Kotlin, Android Custom View / Canvas, Jetpack Compose, Gradle |
| Distribution | APK via GitHub Actions and Releases |
| Status | Bluetooth HID proof of concept, early hardware testing |

## Native performance

HIDBT uses Kotlin and direct Android SDK APIs. The touchpad uses a native Custom View, Canvas and MotionEvent; the system IME handles text entry. Jetpack Compose is reserved for settings and device management. The input engine minimizes allocations, preserves report ordering and avoids blocking the UI thread. No Flutter, React Native, WebView or JavaScript runtime. JNI/NDK is not required unless profiling demonstrates a need.

## Native Mode

The default screen uses the actual selected Android keyboard, a native touchpad and three rows of extra keys (Esc, Tab, modifiers, navigation, Fn). Fn turns the next 1–9, 0, Q or W typed into F1–F9, F10, F11 or F12. Hiding the IME expands the touchpad. Portrait and landscape layouts adapt to available space. Extra keys, pointer movement, clicks, scrolling and text committed by the system keyboard are sent to the connected host; nothing is stored or logged. In portrait, the extra keys are hidden together with the keyboard, and one line above the keyboard shows the text just typed until 5 seconds after the last key, and its eye button hides it, for example for a password. Text needs a US keyboard layout on the host, and emoji or accented letters cannot be sent.

## Roadmap

Keyboard and touchpad are the initial release scope. Gamepad is a later expansion after the core transport is stable.

See [Project plan](docs/PROJECT_PLAN.md) for architecture, milestones, acceptance criteria and compatibility risks.

## Compatibility

Bluetooth alone does not guarantee HID compatibility. The Android device must support the HID Device profile, and the target must accept the corresponding HID reports. A touchpad is presented as a standard HID mouse; native precision-trackpad gestures are not promised. Generic gamepad support will require separate validation.

HID connectivity is implemented and has connected to one physical host; no compatibility matrix exists yet. License is not yet selected.
