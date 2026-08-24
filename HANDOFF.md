# Handoff: Stow — Google 71 last (or medium polish)

CREATE, rename, MERGE, verified Review, and a **6-app medium folder** are proved. Next is Google 71 if you want the big one, or polish (Review flicker, Shizuku factory, usage-stats template).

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
& $adb shell settings put secure enabled_accessibility_services "app.stow/.a11y.StowApplyService"
& $adb shell settings put secure accessibility_enabled 1
& $adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh
```

`install -r` often sets `accessibility_enabled=0`. `am force-stop app.stow` **removes** Stow from `enabled_accessibility_services`. Pixel HOME = Pixel Launcher **Always**. Density override **379**.

Do not commit `stow-*.xml` dumps. Daily driver. Leave dock Tools/Google/AI Box and unnamed Taco Bell folder alone.

## Device

Pixel 10 Pro XL `mustang`, serial `58200DLCQ0053Y`, launcher 17 / versionCode **907**.

Saved plans: **Google** (71), **StowTest** (3), **StowPing** (0), **StowMed** (6: Clock, Contacts, Calendar, Drive, Photos, Meet).

Home throwaways:

- **Folder: StowTest, 3 items** — Settings, Chrome, Calculator
- **Folder: StowMed, 4 or more items** — Photos, Drive, Meet, Calendar, Contacts, Clock (open sheet showed all 6; Pixel caps the closed desc at “4 or more”)

## Proved

- Planner, templates, save.
- CREATE 2 via Move-item, IME **Done** rename.
- MERGE extra apps via TalkBack `Add to \<name\> folder. Row …`.
- Remaining after CREATE: park + same drop (StowMed’s 3rd–6th).
- Review a11y snapshot: `StowMed — merge 0 new (had 6)` (no Unverified).

## Not proved

- Pixel App Functions (`getCurrentWorkspace` factory 3000).
- Google 71 (do not Apply until you mean to; folder sheet will scroll; Review a11y probe skips plans with >20 apps so Google Review stays unverified unless we raise the cap).

## Medium-plan notes

- StowMed Confirm was `create 6` unverified (folder did not exist yet), then apply: create 2 + `addToFolder: drop StowMed -> true` for Meet, Calendar, Contacts, Clock (and Photos/Drive as the pair). ~90s.
- Closed icon says “4 or more items”; open the sheet to count.
- `addRemaining` Manage-apps path was not used; closed-folder Move-item drop was enough.

## Next

1. Google 71 only when the user asks — raise a11y Review cap or skip probing that folder; adding 69 extras will take several minutes.
2. Optional: keep Shizuku for draganddrop; do not call `removeItem`.
3. Optional polish: Review HOME flicker, “Not on home” filter with empty snapshot.

## Hard rules

No root, no `launcher.db`, no starting unexported Folder Creator, no `removeItem` / unpublished `moveItem`.
