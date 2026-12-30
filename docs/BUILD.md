# Build HIDBT

Initialization uses Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17 and Android SDK 35. The GitHub Actions runner supplies the toolchain. No local installation is required.

Open Actions → Android CI → a successful run → Artifacts → hidbt-debug. Extract the APK and install it on Android. The initial screen is Native Mode, using the actual Android keyboard, visually hidden local IME editor, touchpad and sticky shortcut controls. Tap Connect to pair or choose a host; extra keys and the touchpad are then sent to it. Text typed with the system keyboard is not. Test keyboard show/hide, typing, shortcuts and rotation in portrait and landscape.

Gradle is provisioned by setup-gradle in CI. A checked-in Gradle Wrapper is still pending (including its binary JAR). Compose will be introduced in a subsequent milestone. The system IME controls its own layout. IME-to-HID translation and drag are pending.

Physical installation and Bluetooth testing must be done on real hardware.
