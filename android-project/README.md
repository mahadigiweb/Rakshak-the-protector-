# RAKSHAK – THE PROTECTOR

**Developed by MahaDigiweb · Contact: 9011133698**

Production-oriented native Android antivirus and mobile security application built with Kotlin, Jetpack Compose, Material 3, MVVM, Room Database, WorkManager, and Android Keystore.

## Architecture Overview
- **Minimum SDK**: Android 8.0 (API 26)
- **Target / Compile SDK**: Android 15 (API 35)
- **UI**: Jetpack Compose + Material 3 (Dark Navy `#070D1A`, Electric Blue `#2563EB`, Emerald `#10B981`, Light & Dark themes, English & Marathi `values-mr`)
- **Database**: Room (`RakshakDatabase`) with SHA-256 signatures, phishing domains, scan reports, quarantine ledger, and signed database metadata
- **Security**: Android Keystore AES-256-GCM encryption (`KeystoreManager`), `allowBackup="false"`, `usesCleartextTraffic="false"`, ECDSA signed signature updates with rollback protection
- **Background & Network**: `WorkManager` periodic app audit (`PeriodicSecurityScanWorker`) and explicit opt-in `VpnService` (`RakshakDnsVpnService`)

## Building Debug APK & Release AAB in Android Studio
1. Open the `android-project/` folder in Android Studio Ladybug or newer.
2. Sync Gradle (`libs.versions.toml` + KSP).
3. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. Build debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
5. Build signed Release Android App Bundle (`.aab`) for Google Play Store:
   ```bash
   export RAKSHAK_KEYSTORE_PATH=/path/to/upload-keystore.jks
   export RAKSHAK_KEYSTORE_PASSWORD=your_store_password
   export RAKSHAK_KEY_ALIAS=rakshak_upload
   export RAKSHAK_KEY_PASSWORD=your_key_password
   ./gradlew bundleRelease
   ```
   Output AAB: `app/build/outputs/bundle/release/app-release.aab`

## Privacy & Google Play Compliance
- Never claims 100% malware detection; transparently documents Android OS sandboxing.
- Never silently uninstalls applications or disables Google Play Protect.
- Uses `ACTION_OPEN_DOCUMENT` / SAF for user-selected files and `QUERY_ALL_PACKAGES` strictly for security inspection.
