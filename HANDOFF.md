# Handoff: Stow — next after MERGE

CREATE, rename, and MERGE are **proved** on mustang. Next: a medium plan (not Google 71).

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
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell pm grant app.stow android.permission.POST_NOTIFICATIONS
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell settings put secure accessibility_enabled 1
```

`install -r` often sets `accessibility_enabled=0`. Put it back to `1` and check `dumpsys accessibility` for `label=Stow`. Pixel HOME must be Pixel Launcher **Always**. Display density override is now **379** (was 330).

Do not commit `stow-*.xml` dumps. Daily driver: tiny throwaway folders only. Leave dock Tools/Google/AI Box and unnamed Taco Bell folder alone. Do not Apply **Google** (71).

## Device

Pixel 10 Pro XL `mustang`, serial `58200DLCQ0053Y`, launcher 17 / versionCode **907**. 1344×2992, density override **379**.

Saved plans: **Google** (71 — do not Apply), **StowTest** (Chrome + Settings + Calculator, 3 apps), **StowPing** (0 apps, ignore).

Home: **Folder: StowTest, 3 items** at `[316,984][521,1319]` containing Settings, Chrome, Calculator.

## Proved

- Planner, templates, save.
- CREATE: Move-item → `Create folder with: \<icon\>`.
- Rename: Gboard **Done** (`key_pos_ime_action`), then close sheet. Closed icon `Folder: StowTest`.
- **MERGE:** existing named folder → open sheet, skip members already inside, park missing app, Move item → click **`Add to StowTest folder. Row …`**. Log `addToFolder: drop StowTest -> true`. Dump `Folder: StowTest, 3 items` with Calculator inside.

## Not proved

- ReviewPrep still says **CREATE** when Shizuku snapshot is unverified. Apply-time short-circuit (`gestureFallback` if folder exists → `mergeInto`) is what made MERGE work. Review UI still showed `StowTest — create 3`.
- `dispatchGesture` still does not pick up workspace icons. Drag stroke must not count as merge success (already gated: icon still parked → fail).
- Medium plan / Google 71.

## What MERGE learned

1. Pixel 17 Move-item drop labels are TalkBack sentences: `Add to StowTest folder. Row 3, column 2 in Home screen 1 of 1`. Not `Add to folder: StowTest`. `Add to folder with Taco Bell` is a *new* folder, reject it.
2. After rename, `folder_name` hint is empty. Detect the open sheet via `:id/folder_content` or editable EditText whose text equals the plan name.
3. `ACTION_CLICK` on the folder can miss while the apply notification shade is up. `dismissShade` + tap folder center if the sheet does not open.
4. Fake drag success parked duplicate icons. `dragAppIntoFolder` now returns true only if the a11y drop succeeded **and** the icon is no longer on the workspace.
5. Confirm still sits in the bottom button row; tap ~`(672, 2812)` at density 379.

## Next

1. Optionally teach ReviewPrep an a11y folder snapshot so Confirm says MERGE not CREATE.
2. Medium plan (small real folder, not 71 Google).
3. Google 71 last.

## Files

- `AccessibilityFolderApplier.kt` — `mergeInto`, `folderMemberLabels`, `addToFolderByA11yMove`, `dragAppIntoFolder`
- `NodeMatch.kt` — `isAddToNamedFolder` (TalkBack phrasing), `isAddToFolderDrop`, `isFolderNameEdit`, `folderContentLabel`
- `NodeMatchTest.kt`

## Hard rules

No root, no `launcher.db`, no starting unexported Folder Creator, no `removeItem` / unpublished `moveItem`.
