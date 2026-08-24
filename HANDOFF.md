# Handoff: Stow — medium plan next

CREATE, rename, MERGE, and **verified Review** are proved. Next: a medium plan (not Google 71).

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

```powershell
cd C:\Users\ladri\Stow
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell pm grant app.stow android.permission.POST_NOTIFICATIONS
# Preserve other a11y services; force-stop drops Stow from this list.
& $adb shell settings put secure enabled_accessibility_services "app.stow/.a11y.StowApplyService"
& $adb shell settings put secure accessibility_enabled 1
# Shizuku (USB ADB; no user tap except first-time Allow in Stow):
& $adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh
```

`install -r` often sets `accessibility_enabled=0`. `am force-stop app.stow` **removes** Stow from `enabled_accessibility_services`. Pixel HOME must be Pixel Launcher **Always**. Density override **379**.

Do not commit `stow-*.xml` dumps. Daily driver: tiny throwaway folders only. Leave dock Tools/Google/AI Box and unnamed Taco Bell folder alone. Do not Apply **Google** (71).

## Device

Pixel 10 Pro XL `mustang`, serial `58200DLCQ0053Y`, launcher 17 / versionCode **907**.

Saved plans: **Google** (71 — do not Apply), **StowTest** (Chrome + Settings + Calculator), **StowPing** (0 apps).

Home: **Folder: StowTest, 3 items** (Settings, Chrome, Calculator).

Shizuku 13.5.4 is installed. USB ADB starts it. Stow shows **Shizuku: ready** after Allow. Pixel `getCurrentWorkspace` still **factory-fails** (AppFunctionException 3000 — no public no-arg constructor). Review verification uses **a11y folder open** for queued plans with ≤20 apps.

## Proved

- Planner, templates, save.
- CREATE via Move-item `Create folder with:`.
- Rename via Gboard **Done**.
- MERGE via TalkBack drop `Add to StowTest folder. Row …`.
- **Review:** Apply this StowTest → `StowTest — merge 0 new (had 3)` (no Unverified layout) → Confirm → `StowTest — skipped`.

## Not proved

- Pixel App Functions workspace snapshot (`getCurrentWorkspace` / `getInstalledApps` / `removeItem` all 3000).
- Medium plan / Google 71.

## What this session learned

1. Start Shizuku from the PC: `adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh` after opening Shizuku once so `start.sh` exists (View command).
2. First Stow launch after that: tap **Shizuku: not ready** → **Allow all the time**. Reinstall of Stow may need Allow again; force-stop + cold start can show ready if already authorized.
3. `cmd app_function … WorkspaceAppFunctions#getCurrentWorkspace` still: *Unable to instantiate class … provide a public no-arg constructor (code 3000)*. Shizuku ready ≠ verified snapshot.
4. A11y Review probe HOMEs, opens the queued folder, reads members, maps labels → packages, returns verified snapshot. Do not probe plans with >20 apps (skips Google 71).

## Next

1. Medium plan (small real folder, not 71 Google).
2. Optional: keep Shizuku for `input draganddrop` later; still do not call `removeItem`.
3. Google 71 last.

## Files

- `ShizukuWorkspaceReader.kt` — App Function still unverified
- `LabelPackages.kt` — folder labels → packages
- `StowViewModel.prepareReview` — a11y snapshot fallback
- `AccessibilityFolderApplier.readNamedFolder`

## Hard rules

No root, no `launcher.db`, no starting unexported Folder Creator, no `removeItem` / unpublished `moveItem`.
