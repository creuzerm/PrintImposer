# Developer Setup

## Prerequisites

- **JDK:** OpenJDK 17 or 18
- **Android SDK:** API 34 (`platforms;android-34`, `build-tools;34.0.0`, `platform-tools`)
- **Gradle:** Uses the included Gradle 8.7 wrapper (`./gradlew` / `.\gradlew.bat`)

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
