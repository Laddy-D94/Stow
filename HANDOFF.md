# Handoff: Stow — prove folder rename + MERGE on mustang

You are continuing **Stow** (`app.stow`). Planner is fine. CREATE via Pixel **Move item → Create folder with: \<icon\>** is real. The closed folder often stays titled **Tools** because Back/wrong-scrim cancels the rename. Next: commit the plan name without a manual tap, then MERGE.

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` / `origin/main` |
| HEAD | `01da1eb` — `fix: dismiss apply notification shade before parking icons` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

```powershell
cd C:\Users\ladri\Stow
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell pm grant app.stow android.permission.POST_NOTIFICATIONS
```

Re-enable **Stow** in Accessibility after `install -r` if Apply target/a11y show off. Pixel HOME must be Pixel Launcher **Always** (AutoTools also registers HOME).

Do not commit `stow-*.xml` dumps. Phone is a daily driver: tiny throwaway folders only. Leave dock Tools/Google/AI Box and the unnamed Taco Bell folder alone.

## Device

Pixel 10 Pro XL `mustang`, serial `58200DLCQ0053Y`, launcher 17 / versionCode **907**. Apply gated on that triple. Display 1344×2992, density override 330.

Saved plans: **Google** (71 — do not Apply), **StowTest** (Chrome + Settings), **StowPing** (0 apps, ignore).

## Proved

- Planner, templates, save.
- CREATE: Move-item a11y drop creates a 2-item folder (auto-title **Tools**).
- `SET_TEXT` on `folder_name` writes StowTest in the **open** sheet.

## Not proved

- Closed home icon labeled **StowTest** without a human tapping the scrim.
- MERGE into an existing folder.

## What this session learned (logcat `StowApply`)

1. `nameCreatedFolder: SET_TEXT StowTest -> true` then `commitFolderRename: field=Rect(798, 659 - 1157, 791)`.
2. Tapping **y≈539 / 459** hits the **workspace icon row** (~y=518), not the scrim. Folder stays Tools.
3. Tapping **y=658** is the **name field itself**.
4. Handoff’s working **manual** tap was ~**y=240** (At a Glance band). Code now aims `(width/2, 260)` and `(left, 260)` plus `(80, 900)`, clicks `drag_layer` if present, **never Back**.
5. Apply notification shade can steal the window during `parkFromDrawer` (`items=[… Stow is applying folders …]`). `dismissShade` now runs at gesture start, park start, and before long-press.

## Next

1. Sideload `01da1eb`, delete any leftover **Folder: Tools, 2 items** (not the dock Tools), Confirm **StowTest**. Watch log for `commitFolderRename` / `after HOME named=`. Home dump must show `Folder: StowTest, 2 items`.
2. If still Tools: dump UI **while the folder sheet is open** and click the real scrim node; do not guess Y near the icon row.
3. Then MERGE: add one extra app into StowTest via `mergeInto`.
4. Save/Confirm sit in the gesture inset (`y≈2860–2959`). Tap the **top** of the row (y≈2868).

## Files

- `app/src/main/java/app/stow/apply/AccessibilityFolderApplier.kt` — `commitFolderRename`, `parkFromDrawer`, `gestureFallback`
- `app/src/main/java/app/stow/apply/NodeMatch.kt` — `scrimTaps`, `isDragLayer`
- `app/src/test/java/app/stow/NodeMatchTest.kt`

## Hard rules

No root, no `launcher.db`, no starting unexported Folder Creator, no `removeItem` / unpublished `moveItem`.
