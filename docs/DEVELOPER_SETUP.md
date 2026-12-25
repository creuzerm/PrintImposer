# Developer Setup

## Prerequisites

- **JDK:** OpenJDK 17 or newer
- **Android SDK:** API 37.2 (`platforms;android-37.2`, `build-tools;36.0.0`, `platform-tools`)
- **Gradle:** Uses the included Gradle 9.8.1 wrapper (`./gradlew` / `.\gradlew.bat`)

## Configure Local SDK Path

Create a `local.properties` file in the repository root (gitignored) pointing to your local Android SDK installation:

```properties
sdk.dir=/path/to/Android/Sdk
```

On Windows, escape backslashes and colons:

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```

## Build, Test & Lint

### Linux / macOS
```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

### Windows PowerShell
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk` using application ID `com.creuzerm.printimposer.debug` so it installs side-by-side alongside any release build without overwriting app data.

## Installing via ADB

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## CI & Releases

- **[Build, Test & Lint](../.github/workflows/build-apk.yml)** runs `testDebugUnitTest lintDebug assembleDebug` on every push and pull request to `main` and uploads the debug APK.
- **[Release APK](../.github/workflows/release.yml)** runs on `v*` tags (or manual dispatch). It checks the tag looks like `vX.Y.Z` with minor and patch at 99 or below (`versionCode = major * 10000 + minor * 100 + patch`), fails if the signing secrets (`SIGNING_KEYSTORE_B64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`) are missing, runs tests and lint, builds the signed APK, and publishes it with `.sha256`, `SHA256SUMS.txt` and a build-provenance attestation.
- Both workflows use a read-only token by default (the release job alone can write releases and attestations), don't keep checkout credentials, and pass tag names and secrets through environment variables rather than pasting them into scripts.
