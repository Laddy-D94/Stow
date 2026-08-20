# Handoff: Stow — native Apply works on mustang; harden rename + MERGE next

You are continuing **Stow**, a sideloaded Kotlin/Compose Android app (`app.stow`). The planner is in good shape. **Native Apply now creates a real Pixel folder** on a Pixel 10 Pro XL. Do not rebuild the planner.

Pass this back to **Build** for follow-on work. Forge proved CREATE on device 2026-08-19.

## Repo and machine

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub (private) | https://github.com/Laddy-D94/Stow |
| Branch | `main` tracking `origin/main` |
| Package | `app.stow` |
| JDK | `C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot` |
| SDK | `%LOCALAPPDATA%\Android\Sdk` (compileSdk / minSdk / targetSdk **35**) |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |
| Plan | `docs/superpowers/plans/2026-08-19-stow.md` (planner tasks done) |

```powershell
cd C:\Users\ladri\Stow
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell pm grant app.stow android.permission.POST_NOTIFICATIONS
```

Then enable **Stow** in Accessibility. `install -r` can drop the service after `accessibility_service.xml` changes — turn it back on before Confirm.

Do not commit `stow-*.xml`, `_parse_*.py`, `_patch*.py`, or `shot-*.png` (local dumps).

## Device (verify here, not emulator)

Pixel 10 Pro XL, product **`mustang`**, Android 17 (SDK 37), serial `58200DLCQ0053Y`.

- HOME is **Pixel Launcher** (`com.google.android.apps.nexuslauncher/.NexusLauncherActivity`). AutoTools also registers HOME; set Pixel → Always.
- Launcher versionName **17**, versionCode **907**. Apply is gated on `mustang` + that package + `907`. An OTA that bumps `versionCode` disables Apply until `DeviceProfile.LAUNCHER_VERSION_CODE` is updated.
- Display 1344×2992, density 480 with override **330**.
- Saved plans: **Google** (71 apps — do not Apply while debugging), **StowTest** (Chrome + Settings).

## What works (proved on this phone)

1. **Park:** All Apps icon has a11y action `Add to home screen` (not on the icon as a generic action until QPR2; also a long-press menu row `id/system_shortcut`). After add, **HOME and wait**. Verify on the **workspace** tree, not All Apps. Pixel a11y nodes often have **empty `viewIdResourceName`** — do not require parent IDs.
2. **Folder create:** `dispatchGesture` / `continueStroke` returns true but **does not pick up workspace icons**. Use Pixel workspace actions: **Move item** → **Create folder with: \<other icon\>**. `adb shell input draganddrop` can move icons; a11y gestures cannot.
3. **Name:** Pixel auto-titles new folders **Tools**. `SET_TEXT` on `folder_name` writes the plan name, but **BACK discards the icon label**. Commit by tapping the **scrim** (~y 240), not Back. After a 2026-08-19 re-Confirm, the open folder showed StowTest while the closed icon still said Tools until a scrim tap. Then home became `Folder: StowTest, 2 items` (Chrome + Settings).
4. **Shade:** the Apply notification can steal focus (`NotificationShade`). Dismiss it or treat System UI as skippable. A phone call mid-Apply will also blow the rename.

## What is not done

- **MERGE** into an existing folder (Review `mergeInto`) — not proved.
- **Medium / Google 71-app** plans — do not start with Google.
- Gesture workspace pickup still dead. Leave it if Move-item keeps working.
- Shizuku `getCurrentWorkspace` still fails factory instantiation. Review stays Unverified. Bonus only.
- Save/Confirm sit near the gesture-nav inset. Tap the **top** of the row.

## Hard rules

- No root, no `launcher.db`, no starting unexported Folder Creator, no unpublished `moveItem`, no published `removeItem`.
- Accessibility idle except during Apply.
- Pin shortcut is last resort after native fail, never the default.
- Daily-driver phone: tiny throwaway folders only. Leave the Taco Bell unnamed folder and dock Tools/Google/AI Box alone.

## Suggested next (Build)

1. Make rename commit reliable inside Confirm (scrim tap, not Back). Re-prove: delete StowTest by hand, Confirm StowTest, home icon must say StowTest without a manual follow-up.
2. Prove MERGE on a 2-app plan into an existing folder.
3. Then a medium plan. Google 71 last.
4. Keep Accessibility on across `install -r`. Dismiss the apply shade before folder gestures.

## Files

- `app/src/main/java/app/stow/apply/AccessibilityFolderApplier.kt`
- `app/src/main/java/app/stow/apply/NodeMatch.kt`
- `app/src/main/java/app/stow/apply/ShellInput.kt`
- `app/src/main/res/xml/accessibility_service.xml` (`flagRetrieveInteractiveWindows`)
- `app/src/test/java/app/stow/NodeMatchTest.kt`

## The job in one line

Harden Confirm so the Pixel folder **keeps the plan name** without a manual scrim tap, then prove MERGE. CREATE is already real on this mustang.
