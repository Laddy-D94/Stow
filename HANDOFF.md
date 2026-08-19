# Handoff: Stow — make native Apply actually work on a Pixel 10 Pro XL

You are continuing **Stow**, a sideloaded Kotlin/Compose Android app. The planner is in good shape. **Native Apply is not.** That is the job.

Do not rebuild the planner. Do not replace Pixel Launcher. Do not write `launcher.db`. Do not `am start` Pixel’s unexported Folder Creator. Do not call unpublished `moveItem` or published `removeItem`. Success is: Confirm Apply → a **real Pixel Launcher folder** on the home screen with the planned apps.

## Repo and machine

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub (private) | https://github.com/Laddy-D94/Stow |
| Branch | `main` tracking `origin/main` |
| HEAD (when this file was written) | `8697b1b` — `fix: treat Pixel as home when AutoTools also registers HOME` |
| Package | `app.stow` |
| JDK | `C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot` |
| SDK | `%LOCALAPPDATA%\Android\Sdk` (compileSdk / minSdk / targetSdk **35**) |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |
| Plan | `docs/superpowers/plans/2026-08-19-stow.md` (all 14 tasks implemented) |

```powershell
cd C:\Users\ladri\Stow
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell pm grant app.stow android.permission.POST_NOTIFICATIONS
```

Then enable **Stow** in Accessibility. Optional: Shizuku, usage access.

## Device (must verify on this phone, not emulator)

Pixel 10 Pro XL, product **`mustang`**, Android 17 (SDK 37), build `CP2A.260805.005`, serial `58200DLCQ0053Y`.

- Default HOME is now **Pixel Launcher** (`com.google.android.apps.nexuslauncher/.NexusLauncherActivity`). We set **Always** during testing because **AutoTools** (`com.joaomgcd.autotools`) also registers as HOME and was causing the system chooser.
- Pixel Launcher versionName **17**, versionCode **907**. Apply is gated on exact `mustang` + that package + `907`. An OTA that bumps `versionCode` will disable Apply until you update `DeviceProfile.LAUNCHER_VERSION_CODE`.
- Display 1344×2992, density 480 with override **330**.
- Stow is **already installed** (`app.stow` 0.1.0). Accessibility for Stow was left **on**. Saved plans on device: **Google** (71 `com.google.*` launchables) and **StowTest** (Chrome + Settings).

Pixel Launcher internals (pulled from this phone, not exported):

- `FolderCreatorActivity` — action `com.android.launcher3.FOLDER_CREATION`
- `OrganizerActivity` — action `com.android.launcher3.ORGANIZER`
- App Functions: `getCurrentWorkspace`, `getInstalledApps`, `getInstalledWidgets`, `removeItem`. `moveItem` exists in DEX, **not published**.
- `cmd app_function execute-app-function … getCurrentWorkspace` currently throws AppFunctionException 3000 (cannot instantiate `WorkspaceAppFunctions`).

## What is done and working

Planner, persistence, Review math, device gate, a11y service declaration, Shizuku reader (bonus path), last-resort pin shortcut.

On-device we confirmed:

- App launches.
- Template chips, search, multi-select, Save.
- Google template pre-fills Google apps.
- **Apply target: yes** after the AutoTools HOME fix (`DeviceProfile.pickLauncherPackage`).
- Accessibility can be turned on; Review shows `StowTest — create 2`.

JVM tests: `.\gradlew.bat :app:testDebugUnitTest` is green.

## What is broken (this is the work)

**Native Apply does not create a Pixel folder.** Confirm on `StowTest` left the home screen unchanged. Result UI: `StowTest - failed` + Pin shortcut.

Sequence we observed:

1. First Confirm: HOME opened **“Select a Home app”** (Pixel vs AutoTools). Apply aborted. We set Pixel Launcher → Always.
2. Second Confirm: Pixel Launcher came to front (good — “Home first” fix is in). After ~40s still **no `StowTest` folder**. Stow still reported failed.

Likely remaining defects in `AccessibilityFolderApplier.kt` (final-review leftovers that were parked):

1. **`openAppDrawer` is too loose.** After a swipe it treats *any* accessibility tree as success (`drawerOpen(svc) || nodesOf(svc) != null`). If All Apps never opened, `parkFromDrawer` searches the home tree and fails for drawer-only apps.
2. **Park drop coordinates are guesses** (about 22–38% of screen) with folder-create hover dwell. A “successful” drawer drag may never land on the workspace.
3. **Folder Creator path rarely sees a create UI** after Home. A normal Pixel workspace has no “Folder name” / “Create folder” until you enter Organizer. Gesture path has to do the real work.
4. **Save/Confirm sit in the gesture-nav inset** (`y≈2860–2959` on 2992). ADB taps miss unless aimed at the *top* of the row. Fix padding so Save/Confirm sit above the nav bar.
5. Shizuku `getCurrentWorkspace` still fails factory instantiation → Review is **Unverified** → merge detection off. Fine for v1 if create works.

Apply entry: `StowViewModel.confirmApply` → `ApplyQueue` → `AccessibilityFolderApplier`.

- CREATE: `folderCreator` then `gestureFallback`
- MERGE: `mergeInto` only
- It **Homes first**, then waits until `rootInActiveWindow` is `com.google.android.apps.nexuslauncher`
- Do not `startActivity` Stow to stay in front during Apply

## Hard rules

- No root, no `launcher.db`, no starting unexported launcher activities.
- No `removeItem` / unpublished `moveItem`.
- Accessibility idle except during Apply.
- Pin shortcut is last resort after native fail, never the default.
- Pixel 10 Pro XL / launcher 17 / versionCode 907 is the only Apply target.

## Definition of done (prove on the phone)

1. Create a 2-app plan named **`Stow Test`** (or reuse `StowTest`).
2. Confirm Apply with Accessibility on, Pixel Launcher default HOME.
3. Home screen shows a **native Pixel folder** with that name containing those two apps (uiautomator dump or screenshot).
4. User can delete that folder by hand.
5. `.\gradlew.bat :app:testDebugUnitTest` still green.
6. Push to `origin/main`.

Do **not** apply the 71-app Google plan while debugging.

## Suggested attack order

1. `adb logcat` during one Confirm. Watch `AccessibilityFolderApplier` / queue outcomes. Dump UI after Home, after drawer swipe, after each drag.
2. Tighten `openAppDrawer`: success only if All Apps is actually open (search field, A–Z list, not merely `nodesOf != null`).
3. Park flow: long-press app in drawer → “Add to home” if that control exists; then drag on the workspace with **pickup long-press (~500ms) then hover dwell 450ms**. Sweep leftover workspace siblings into the folder; fail if they remain.
4. Lift Save/Confirm above the gesture inset.
5. Only then try MERGE into an existing folder.
6. Shizuku workspace read is bonus; don’t block on the App Function factory bug.

## Files that matter

- `app/src/main/java/app/stow/apply/AccessibilityFolderApplier.kt` — the bug
- `app/src/main/java/app/stow/apply/ApplyQueue.kt`
- `app/src/main/java/app/stow/apply/MustangProfile.kt`
- `app/src/main/java/app/stow/ui/StowViewModel.kt` — `confirmApply`
- `app/src/main/java/app/stow/a11y/StowApplyService.kt`
- `app/src/main/java/app/stow/planner/DeviceProfile.kt` — `pickLauncherPackage`
- `app/src/test/java/app/stow/ApplyQueueTest.kt`

## Product context

Stow is the missing front door to Pixel’s own Folder Creator / Organizer. Templates use `ApplicationInfo.category` plus Google (`com.google.*` + Play/Chrome extra allowlist) and a shipped Finance package list. Collections-style grouping is those templates, not a Play widget clone.

Owner: Laine / Laddy-D94. Phone is a daily driver — don’t wipe the home screen; use a tiny throwaway folder.

## The job in one line

Make Confirm Apply create one real Pixel folder on this mustang, then push.
