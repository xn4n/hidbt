# Build HIDBT

Initialization uses Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17 and Android SDK 35. The GitHub Actions runner supplies the toolchain. No local installation is required.

Open Actions → Android CI → a successful run → Artifacts → hidbt-debug. Extract the APK and install it on Android. The initial screen is an adaptive fullscreen keyboard preview (portrait and landscape) only; it does not pair or transmit input.

Gradle is provisioned by setup-gradle in CI. A checked-in Gradle Wrapper is still pending (including its binary JAR). Compose, Bluetooth permissions and HID registration will be introduced in subsequent milestones. The preview is not a complete accessible keyboard.

Physical installation and Bluetooth testing must be done on real hardware.
