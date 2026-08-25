# Handoff: Stow -- StowMid CREATE proved; do not Apply Google 71

CREATE/rename/MERGE/StowMed/StowMid are proved. Do **not** Apply Google 71.

## 2026-08-24 StowMid CREATE proved (~8:38 PM MT)

Sideloaded HEAD `a9da333` (on `0235d6a` multi-page park). Review `StowMid -- create 6`. CREATE pair + addRemaining added=4 skipped=0 folder=true. Rename IME Done, not Back.

**Real members** (opened folder on workspace page 2): Gmail, Maps, YouTube, Files, Weather, Keep Notes. Label StowMid. Not dock.

First two Applies that day FAILED (added=0): those five apps already lived on page 2, page-1 park never saw them, Weather widget false-positived. Fail-closed UI said failed (correct). Park fix: other-page app icons count as parked; widgets do not; CREATE pair stays on the page where two real icons were found.

No damage to StowTest, StowMed, StowPing, dock, Google, unnamed Taco Bell, or the stray Home icon. Leave that Home icon unless Laine says delete it.

## 2026-08-24 MERGE proved (~7:07 PM MT)

Laine opened StowTest. VLC was eaten. Members: Settings, Chrome, Calculator, VLC. Free workspace icon MERGE. Photos drawer-park MERGE earlier that day still failed (Photos lives in StowMed).

## Code on this track (local main, not pushed)

- `0235d6a` treat other-page workspace icons as parked for CREATE
- `a9da333` drop unused duplicate WorkspacePark helpers
- `d62e8f5` MERGE park-wait + fail-closed when added=0
- `c7196c8` retry nameCreatedFolder until a workspace folder appears

Dock-band skip. Never Back to commit a name. Fail-closed: added=0 + missing nonempty = FAIL. Widgets (At a Glance / Weather chip / LauncherAppWidgetHostView) are not app icons.

## Repo

| | |
|---|---|
| Local | `C:\Users\ladri\Stow` |
| GitHub | https://github.com/Laddy-D94/Stow (private) |
| Branch | `main` |
| Spec | `docs/superpowers/specs/2026-08-19-stow-design.md` |

Saved plans: **Google Apps** (71), **StowTest** (4), **StowPing** (2), **StowMed** (6), **StowMid** (6, created on page 2).

Stow #1 is an OPEN DRAFT PR based on `430714b`. `gh` is not authed here. Do not push unless Laine asked. Do not commit stow-prefs* / merge-retry.log / `_*.py` / `.bak`.

## Why 71 failed (still true)

1. folderNamed("Google") would merge into the existing workspace Google folder -- plan is **Google Apps**.
2. CREATE pair once included dock Camera; folder landed in the dock.
3. Later parks overlapped or rename saw a dock-only tree.

## Proved

StowTest 4, StowMed 6, StowPing 2, StowMid 6 (CREATE+rename 2026-08-24, page 2, IME Done). MERGE into StowTest (VLC). TalkBack Add to <name> folder.

Drawer-park MERGE (Photos) is not proved.

## Next

Do **not** Apply Google 71. Optional: drawer-park MERGE with an app that is not already in another folder. No root, no launcher.db, no unpublished moveItem, no removeItem.

## Hard rules

No root, no launcher.db, no unexported Folder Creator, no removeItem. Leave dock Camera/Tools/Google/AI Box/Messages/Phone. Unnamed Taco Bell folder alone. Stray Home icon alone unless Laine says otherwise.
