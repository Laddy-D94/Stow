# Stow

Sideloaded Pixel folder planner.

## Build

Requires JDK 17 and Android SDK 35.

```powershell
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
```

## Install on a Pixel

Enable unknown sources / USB debugging, then:

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

## Tests

```powershell
.\gradlew.bat :app:testDebugUnitTest
```
