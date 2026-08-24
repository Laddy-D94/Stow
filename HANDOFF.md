# Handoff: Stow — Google 71 not proved; Camera dock slot empty

CREATE/rename/MERGE/StowMed are still proved. Google 71 **failed** on this daily driver. Do not retry until CREATE pair is reliable **off the dock**.

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

Saved plans: **Google Apps** (71, renamed from Google so we do not merge into the workspace **Google** folder), **StowTest** (3), **StowPing** (0), **StowMed** (6).

## Device damage to fix (human)

**Dock Camera is gone.** First 71 try used dock Camera (it is a Google app) as a CREATE pair and turned it into `Folder: Google Apps, 2 items`. That folder was Removed. Dock is now Tools, AI Box, Messages, Phone — **left slot empty**. Please drag **Camera** back into that slot.

Do not Apply Google 71 again until Camera is restored.

## Why 71 failed

1. `folderNamed("Google")` would have merged into the existing workspace Google folder — plan renamed to **Google Apps**. Dock folders are skipped via `isDockBand` (bottom ≥ 82% of screen height).
2. First try: CREATE pair included **dock Camera**. Folder landed in the dock. `findFolder` skipped dock, so `addRemaining` skipped all 69 (`added=0 skipped=69 folder=false`).
3. Chrome already inside StowTest often will not park as a free workspace icon.
4. Later try: parked Chrome + Play Store almost on top of each other (`926,778` vs `937,778`); Move item failed.
5. Last try: pair was far apart; `Create folder with Chrome -> true` but `nameCreatedFolder` saw a stripped tree (`now=` only dock Tools/AI Box) and did not rename. A leftover **Tools, 2 items** folder was Removed.

## Code in this work (not yet 71-complete)

- Skip dock-band folders when deciding MERGE vs CREATE and when dropping into a named folder.
- `ensureTwoWorkspaceIcons` walks the whole plan, skips park failures, skips dock icons, skips pairs closer than 240px.
- `addRemaining` / `mergeInto` skip apps that will not park instead of aborting the whole plan.

## Proved (unchanged)

StowTest 3, StowMed 6, IME Done rename, TalkBack `Add to <name> folder`.

## Hard rules

No root, no `launcher.db`, no unexported Folder Creator, no `removeItem`. Leave dock Tools/Google/AI Box once Camera is back. Unnamed Taco Bell folder alone.
