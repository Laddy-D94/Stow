# Handoff: Stow -- MERGE proved (VLC eaten into StowTest); do not Apply Google 71

CREATE/rename/StowMed are still proved. **2026-08-24 tiny Confirm:** StowPing CREATE+rename (Clock+Calculator) succeeded on mustang at c7196c8.

## 2026-08-24 MERGE Confirm proved (~7:07 PM MT)

Laine opened StowTest. **VLC is in the folder** ("it was eaten"). MERGE into an existing named workspace folder is human-proved.

StowTest members now: Settings, Chrome, Calculator, **VLC**.

How this pass worked: VLC was already a free workspace icon (no parkFromDrawer). addToFolder Move-item / Add to StowTest folder succeeded (added=1). Stow UI said merged 1. Human open of the folder is the proof, not the UI string.

Photos MERGE earlier that day (~6:22 PM) is still a fail: park/home-not-ready, added=0, false "merged 1". Photos already lives in StowMed, which made park flaky. Fail-closed + park-wait is in d62e8f5 but that drawer-park path is **not** device-proved.

## 2026-08-24 MERGE Confirm failed (~6:22 PM MT) -- Photos

On local main after e772ef3. StowTest already had Settings, Chrome, Calculator. Plan added Photos. Review correctly said merge 1 new (had 3). Apply:

- mergeInto: already=[Settings, Chrome, Calculator] missing=[Photos]
- parkFromDrawer: Add to home click for Photos -> true
- parkFromDrawer: home not ready after add Photos
- retry park, then addToFolder: Move item failed for StowTest
- dragAppIntoFolder: a11y add=false stillParked=false
- mergeInto: added=0 skipped=1 then UI said StowTest -- merged 1 (FALSE). Folder still 3. No stray Photos. No CREATE this pass.

## Code in d62e8f5 (local, not device-proved for drawer park)

- After Add to home for a MERGE member, awaitParkedOnWorkspace HOME/refreshes until the icon is on the workspace. Do not Move item / Add to StowTest folder until that verify succeeds. No Back on that path.
- MergeApply.succeeded: if added=0 and missing is nonempty, mergeInto / addRemaining return false. ApplyQueue.outcome reports FAIL, never "merged N" on a no-op.
- Keep a11y Add to <name> folder. No gesture-only. No Back to commit rename. No CREATE when a named workspace folder exists.
- JVM tests: MergeApplyTest + ApplyQueue mergeAddedZero_isFailed_notMerged. gradlew.bat testDebugUnitTest BUILD SUCCESSFUL.

## USB / ADB

Sideload of the d62e8f5 APK succeeded earlier; first retry hung on USB. Later adb devices was empty after reseat. Do not treat a dump as required -- Laine already opened the folder.

**Camera is back on the dock (human restored 2026-08-24).**

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

Saved plans: **Google Apps** (71), **StowTest** (now 4 on home: Settings, Chrome, Calculator, VLC), **StowPing** (2, created on home), **StowMed** (6).

Stow #1 was an OPEN DRAFT PR based on `430714b`. Local only has `main`. `gh` is not authed here -- do not merge that PR if you find it.

Local main is ahead of origin (c7196c8, e772ef3, d62e8f5, 6f575ee, plus this HANDOFF). Do not push unless Laine asked. Do not commit merge-retry.log / stow-prefs*.

## Why 71 failed (still true)

1. folderNamed("Google") would have merged into the existing workspace Google folder -- plan renamed to **Google Apps**. Dock folders are skipped via isDockBand (bottom >= 82% of screen height).
2. First try: CREATE pair included **dock Camera**. Folder landed in the dock. findFolder skipped dock, so addRemaining skipped all 69 (added=0 skipped=69 folder=false).
3. Chrome already inside StowTest often will not park as a free workspace icon.
4. Later try: parked Chrome + Play Store almost on top of each other (926,778 vs 937,778); Move item failed.
5. Last try: pair was far apart; Create folder with Chrome -> true but nameCreatedFolder saw a stripped tree (now= only dock Tools/AI Box) and did not rename. A leftover Tools, 2 items folder was Removed.

## Code on this track

- Skip dock-band folders when deciding MERGE vs CREATE and when dropping into a named folder.
- ensureTwoWorkspaceIcons walks the whole plan, skips park failures, skips dock icons, skips pairs closer than 240px. Dock icons cannot be CREATE pair members (430714b).
- addRemaining / mergeInto skip apps that will not park instead of aborting the whole plan.
- nameCreatedFolder polls until a workspace (non-dock) folder appears. If the a11y tree is stripped to dock-only, it waits, then HOME+refresh. Dock Tools/AI Box is never a rename target. Name commit is still IME Done / scrim tap -- never Back.
- After Add to home for a MERGE member, awaitParkedOnWorkspace HOME/refreshes until the icon is actually on the workspace. Do not call Move item until that verify succeeds. No Back on that path.
- MergeApply.succeeded: if added=0 and missing is nonempty, mergeInto returns false. ApplyQueue reports FAIL, never "merged N".

## Proved

StowTest 4 (Settings, Chrome, Calculator, VLC), StowMed 6, StowPing 2 (CREATE+rename 2026-08-24, IME Done, label stuck). TalkBack Add to <name> folder.

MERGE into existing StowTest is **proved** for a free workspace icon (VLC, 2026-08-24, Laine opened the folder). Drawer-park MERGE (Photos / StowMed occupant) is not proved.

## Next device step

A medium plan. Optional: one drawer-park MERGE to prove d62e8f5 (do not use Photos if it still lives in StowMed). Do **not** Apply Google 71. Do **not** adb-apply a 71 plan.

## Resume (next agent)

Camera is on the dock. Tiny CREATE+rename proved 2026-08-24. MERGE into StowTest proved 2026-08-24 (VLC eaten; Laine opened the folder). Photos park path still broken. Local main is ahead of origin; do not push unless Laine asked. Next: medium plan. Do not Apply Google 71. No root, no launcher.db, no unpublished moveItem, no removeItem.

## Hard rules

No root, no launcher.db, no unexported Folder Creator, no removeItem. Leave dock Camera/Tools/Google/AI Box. Unnamed Taco Bell folder alone.
