# HIDBT

**One device. Multiple controls. Just Bluetooth.**

HIDBT is a planned native Android application that transforms a compatible Android device into a wireless Bluetooth HID keyboard, mouse/touchpad, and eventually a game controller for compatible hosts.

## Goals

- Adaptive fullscreen portrait and landscape keyboard with multi-touch and modifier keys.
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
| Status | Native UI prototype |

## Native performance

HIDBT uses Kotlin and direct Android SDK APIs. Input surfaces use native Custom Views, Canvas and MotionEvent; Jetpack Compose is reserved for settings and device management. The input engine minimizes allocations, preserves report ordering and avoids blocking the UI thread. No Flutter, React Native, WebView or JavaScript runtime. JNI/NDK is not required unless profiling demonstrates a need.

## Roadmap

Keyboard and touchpad are the initial release scope. Gamepad is a later expansion after the core transport is stable.

See [Project plan](docs/PROJECT_PLAN.md) for architecture, milestones, acceptance criteria and compatibility risks.

## Compatibility

Bluetooth alone does not guarantee HID compatibility. The Android device must support the HID Device profile, and the target must accept the corresponding HID reports. A touchpad is presented as a standard HID mouse; native precision-trackpad gestures are not promised. Generic gamepad support will require separate validation.

A native keyboard UI prototype is implemented; HID connectivity and APK build verification are pending. License is not yet selected.
