# Build HIDBT

Initialization uses Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17 and Android SDK 35. The GitHub Actions runner supplies the toolchain. No local installation is required.

Open Actions → Android CI → a successful run → Artifacts → hidbt-debug. Extract the APK and install it on Android. The initial screen is Native Mode, using the actual Android keyboard, an invisible IME input view, touchpad and sticky shortcut controls. Tap Connect to pair or choose a host; extra keys, the touchpad and text from the system keyboard are then sent to it. Test keyboard show/hide, typing, shortcuts and rotation in portrait and landscape.

Gradle is provisioned by setup-gradle in CI. A checked-in Gradle Wrapper is still pending (including its binary JAR). Compose will be introduced in a subsequent milestone. The system IME controls its own layout. Drag is pending.

CI signs the APK with one fixed key from the repository secrets `SIGNING_KEY_BASE64` (PKCS #12, alias `hidbt`) and `SIGNING_PASSWORD`, so a new APK installs over the old one and keeps the permissions and settings. Disconnect the host in the app before updating; updating while connected blocks HID until Bluetooth restarts. Pull request and local builds have another signature and cannot update it. If the key is lost, every user must uninstall once; the owner keeps a backup outside GitHub.

Physical installation and Bluetooth testing must be done on real hardware.
