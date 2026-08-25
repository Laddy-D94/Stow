# Handoff: Stow — MERGE Confirm failed; Camera restored; do not Apply Google 71

CREATE/rename/StowMed are still proved. **2026-08-24 tiny Confirm:** StowPing CREATE+rename (Clock+Calculator) succeeded on mustang at c7196c8.

**2026-08-24 MERGE Confirm failed** (~6:22 PM MT) on local main after e772ef3. StowTest already had Settings, Chrome, Calculator. Plan added Photos. Review correctly said merge 1 new (had 3). Apply:

- `mergeInto: already=[Settings, Chrome, Calculator] missing=[Photos]`
- `parkFromDrawer: Add to home click for Photos -> true`
- `parkFromDrawer: home not ready after add Photos`
- retry park, then `addToFolder: Move item failed for StowTest`
- `dragAppIntoFolder: a11y add=false stillParked=false`
- `mergeInto: added=0 skipped=1` then UI said **StowTest — merged 1** (false success: ApplyQueue treated folder-found as success). Home folder still 3 items. No stray Photos. No Create folder this pass.

This commit fail-closes that path and waits like `nameCreatedFolder` after Add to home. **Next device step is retry MERGE into StowTest (Photos).** Parent decides the next Confirm. Do **not** Apply Google 71. Do **not** adb-apply a 71 plan.

**Camera is back on the dock (human restored 2026-08-24).** That human blocker is cleared.

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

Saved plans: **Google Apps** (71), **StowTest** (3 on home; Photos still missing), **StowPing** (2, created on home), **StowMed** (6).

Stow #1 was an OPEN DRAFT PR based on `430714b`. Local only has `main`. `gh` is not authed here — do not merge that PR if you find it.

## Why 71 failed (still true)

1. `folderNamed("Google")` would have merged into the existing workspace Google folder — plan renamed to **Google Apps**. Dock folders are skipped via `isDockBand` (bottom ≥ 82% of screen height).
2. First try: CREATE pair included **dock Camera**. Folder landed in the dock. `findFolder` skipped dock, so `addRemaining` skipped all 69 (`added=0 skipped=69 folder=false`).
3. Chrome already inside StowTest often will not park as a free workspace icon.
4. Later try: parked Chrome + Play Store almost on top of each other (`926,778` vs `937,778`); Move item failed.
5. Last try: pair was far apart; `Create folder with Chrome -> true` but `nameCreatedFolder` saw a stripped tree (`now=` only dock Tools/AI Box) and did not rename. A leftover **Tools, 2 items** folder was Removed.

## Code on this track

- Skip dock-band folders when deciding MERGE vs CREATE and when dropping into a named folder.
- `ensureTwoWorkspaceIcons` walks the whole plan, skips park failures, skips dock icons, skips pairs closer than 240px. Dock icons cannot be CREATE pair members (`430714b`).
- `addRemaining` / `mergeInto` skip apps that will not park instead of aborting the whole plan.
- `nameCreatedFolder` polls until a **workspace** (non-dock) folder appears. If the a11y tree is stripped to dock-only, it waits, then HOME+refresh. Dock Tools/AI Box is never a rename target. Name commit is still IME Done / scrim tap — **never Back**.
- After Add to home for a MERGE member, `awaitParkedOnWorkspace` HOME/refreshes until the icon is actually on the workspace. Do not call Move item until that verify succeeds. No Back on that path.
- `MergeApply.ok`: if `added=0` and missing is nonempty, `mergeInto` returns false. ApplyQueue reports FAIL, never "merged N".

## Proved

StowTest 3, StowMed 6, StowPing 2 (CREATE+rename 2026-08-24, IME Done, label stuck). TalkBack Add to <name> folder.

MERGE into StowTest (Photos) is **not** proved. Last Confirm was a false success.

## Next device step

Retry **MERGE** into existing StowTest (add Photos). Then a medium plan. Do **not** Apply Google 71. Do **not** adb-Apply until parent Confirm.

## Resume (next agent)

Camera is on the dock. Tiny CREATE+rename proved 2026-08-24. MERGE Confirm failed 2026-08-24 (Photos park/home-not-ready; false "merged 1"). Local main is ahead of origin; do not push unless Laine asked. Next: retry MERGE after this park-wait + fail-closed fix. Then medium. Do not Apply Google 71. No root, no launcher.db, no unpublished moveItem, no removeItem.

## Hard rules

No root, no `launcher.db`, no unexported Folder Creator, no `removeItem`. Leave dock Camera/Tools/Google/AI Box. Unnamed Taco Bell folder alone.
