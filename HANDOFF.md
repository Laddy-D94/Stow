# Handoff: Stow — MERGE into StowTest

Rename is **proved**. CREATE + IME **Done** names the closed home icon. Next: MERGE one extra app into **StowTest**.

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

`install -r` often sets `accessibility_enabled=0` even when Stow stays in `enabled_accessibility_services`. Put it back to `1` and check `dumpsys accessibility` for `Bound services` / label=Stow. Pixel HOME must be Pixel Launcher **Always** (AutoTools also registers HOME).

Do not commit `stow-*.xml` dumps. Phone is a daily driver: tiny throwaway folders only. Leave dock Tools/Google/AI Box and the unnamed Taco Bell folder alone.

## Device

Pixel 10 Pro XL `mustang`, serial `58200DLCQ0053Y`, launcher 17 / versionCode **907**. Apply gated on that triple. Display 1344×2992, density override 330.

Saved plans: **Google** (71 — do not Apply), **StowTest** (Chrome + Settings, 2 apps), **StowPing** (0 apps, ignore).

Home now has **Folder: StowTest, 2 items** at `[892,394][1062,642]` (Chrome + Settings). That is the rename proof. Do not delete it unless you are re-running CREATE.

## Proved

- Planner, templates, save.
- CREATE: Move-item a11y drop creates a 2-item folder (auto-title **Tools**).
- `SET_TEXT` on `folder_name` writes StowTest in the **open** sheet.
- **Closed home icon labeled StowTest** after Confirm StowTest: log `commitFolderRename: IME Done -> true`, dump `Folder: StowTest, 2 items` / `folder_icon_name text='StowTest'`, Stow UI `StowTest — created`.

## Not proved

- MERGE into an existing folder (Shizuku snapshot is unverified, so Review always says CREATE). `dispatchGesture` still does not pick up workspace icons. `Add to folder: StowTest` a11y drop was not confirmed.

## What this session learned

1. SET_TEXT only mutates the EditText. The closed icon stays **Tools** until Gboard **Done** (`key_pos_ime_action`, desc=`Done`, bounds about `[1127,2757][1324,2876]`).
2. `ACTION_CLEAR_FOCUS`, Back, HOME, At a Glance (`y≈240`), and a scrim tap **before** Done all leave the icon as Tools. The EditText can still show StowTest if the Folder view was not destroyed.
3. After Done, a tap right of the sheet (`1270, 720` or `1257, 725`) closes the folder with the name committed.
4. `folder_content` for a top-row StowTest sheet is `[757,394][1198,659]`; `folder_name` is `[798,659][1157,791]`. `nodesOf(rootInActiveWindow)` often misses content while IME is up — use `nodesOfAllWindows`.
5. `y≈871` is **not** empty workspace on this home (YT Music / Paramount+). Do not treat “below the sheet” as a safe generic scrim.
6. A MERGE attempt without a verified snapshot parked extra Chrome/Settings/Calculator icons (drag stroke returned true without pickup). Those extras were **Remove**d. StowTest is still 2 items. StowTest plan is back to **2 apps**.
7. Review Confirm sits in `[33,2794][1311,2893]` (label y≈2826). Tap ~`(672, 2820)`.

## Next

1. MERGE: add one extra throwaway app (Calculator is fine) into existing **StowTest** via `mergeInto` / Pixel **Add to folder: StowTest** (Move item), not a fake drag stroke.
2. ReviewPrep needs a verified workspace (Shizuku) **or** an a11y read of `Folder: StowTest` so Confirm shows MERGE, not CREATE 3. Do not Confirm CREATE against the existing StowTest or you will park duplicates.
3. Log `addToFolderByA11yMove` failures (missing action / no drop target). Drag fallback must not count as success if the icon is still on the workspace.
4. Then a medium plan. Google 71 last.

## Files

- `app/src/main/java/app/stow/apply/AccessibilityFolderApplier.kt` — `commitFolderRename`, `awaitImeDone`, `nameCreatedFolder`
- `app/src/main/java/app/stow/apply/NodeMatch.kt` — `isImeDone`, `isImePackage`
- `app/src/test/java/app/stow/NodeMatchTest.kt`

## Hard rules

No root, no `launcher.db`, no starting unexported Folder Creator, no `removeItem` / unpublished `moveItem`.
