# Handoff: Stow — Camera restored; do not Apply Google 71

CREATE/rename/MERGE/StowMed are still proved. **2026-08-24 tiny Confirm:** StowPing CREATE+rename (Clock+Calculator) succeeded on mustang at c7196c8. Google 71 **failed** earlier. Do not retry 71 yet.

**Camera is back on the dock (human restored 2026-08-24).** That human blocker is cleared. Still do **not** Apply Google 71. Still do **not** adb-apply a 71 plan.

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

Saved plans: **Google Apps** (71), **StowTest** (3), **StowPing** (2, created on home), **StowMed** (6).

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
- `nameCreatedFolder` now polls until a **workspace** (non-dock) folder appears. If the a11y tree is stripped to dock-only, it waits, then HOME+refresh. Dock Tools/AI Box is never a rename target. Name commit is still IME Done / scrim tap — **never Back**.

## Proved

StowTest 3, StowMed 6, StowPing 2 (CREATE+rename 2026-08-24, IME Done, label stuck). TalkBack Add to <name> folder.

## Next device step

Tiny off-dock CREATE+rename is **done** (StowPing). Next is **MERGE** into an existing folder (StowTest or StowPing), then a medium plan. Do **not** Apply Google 71.

## Resume (next agent)

Camera is on the dock. Tiny CREATE+rename proved 2026-08-24. Local main at c7196c8 (ahead of origin; do not push unless Laine asked). Next: MERGE confirm. Then medium. Do not Apply Google 71. No root, no launcher.db, no unpublished moveItem, no removeItem.

## Hard rules

No root, no `launcher.db`, no unexported Folder Creator, no `removeItem`. Leave dock Camera/Tools/Google/AI Box. Unnamed Taco Bell folder alone.
