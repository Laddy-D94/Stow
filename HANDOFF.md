# Handoff: Stow — Camera restored; do not Apply Google 71

CREATE/rename/MERGE/StowMed are still proved. Google 71 **failed** on this daily driver. Do not retry 71 until CREATE+rename is reliable **off the dock**.

**Camera is back on the dock (human restored 2026-08-24).** That human blocker is cleared. Still do **not** Apply Google 71. Still do **not** adb-apply a 71 plan.

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

Saved plans: **Google Apps** (71, renamed from Google so we do not merge into the workspace **Google** folder), **StowTest** (3), **StowPing** (0), **StowMed** (6).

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

## Proved (unchanged)

StowTest 3, StowMed 6, IME Done rename, TalkBack notification `Add to <name> folder`.

## Next device step (tiny only)

Do **not** run Google 71 Apply. Device proof, if anyone touches the phone, is only a **TINY off-dock CREATE+rename** (StowTest, or 2 non-dock workspace apps). Then MERGE, then medium. Not 71.

## Resume (next agent)

Camera is on the dock — no longer blocking. Work on `main` from this HANDOFF. Sideload current build if needed. Confirm CREATE+rename **off the dock** with StowTest or two non-dock apps. Then MERGE, then medium. Do not Apply Google 71. No root, no `launcher.db`, no unpublished `moveItem`, no `removeItem`.

## Hard rules

No root, no `launcher.db`, no unexported Folder Creator, no `removeItem`. Leave dock Camera/Tools/Google/AI Box. Unnamed Taco Bell folder alone.
