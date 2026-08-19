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

## Install on the Pixel 10 Pro XL

```powershell
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell pm grant app.stow android.permission.POST_NOTIFICATIONS
```

Then: enable Stow in Accessibility, optional Shizuku, optional usage access. Confirm Apply will also prompt for notifications if not granted.

Manual device check (not automated in this task): create a throwaway folder named `Stow Test`, confirm it on the home screen, delete it by hand.

## Tests

```powershell
.\gradlew.bat :app:testDebugUnitTest
```
