# Stow — Design Spec

Date: 2026-08-19
Status: Draft pending user review
App: sideloaded Pixel folder planner that creates native Pixel Launcher folders

## Problem

Pixel Launcher folders are created by dragging one icon onto another, then dragging every remaining app in one at a time. There is no public API to create those folders. On a Pixel 10 Pro XL that is a real daily-driver problem: many apps, no bulk add, no search-to-select, no “make me a Finance folder.”

Google already built most of the native machinery and locked the door:

- `FolderCreatorActivity` and `OrganizerActivity` exist in Pixel Launcher 17 (`com.google.android.apps.nexuslauncher`, versionCode 907) and are **not exported**.
- Topic templates already live in that APK: Games, Social, Productivity, Maps, News, Video, Audio, Image, Most used, Accessibility, Other, plus a built-in Google folder name.
- Workspace App Functions exist for agents (`getCurrentWorkspace`, `getInstalledApps`, `getInstalledWidgets`, `removeItem`). `moveItem` is in the DEX but not published. Direct `cmd app_function` currently fails to instantiate `WorkspaceAppFunctions`.

Stow is the missing front door: a planner people will actually use, that applies plans as **real Pixel folders**.

## Goal

A sideloaded Kotlin / Jetpack Compose app whose v1 job is:

1. List every launchable app on the device, with search and multi-select.
2. Name folders and save them as plans.
3. Pre-fill plans from templates that match Pixel’s own topic buckets, plus Google and Finance.
4. Review a queue, then apply it on a Pixel 10 Pro XL so Pixel Launcher itself owns the resulting folders.

Success on this phone: search → template or manual plan → confirm Review → a native Pixel folder exists on the home screen with those apps.

## Non-goals (v1)

- Replacing Pixel Launcher
- Root, writing `launcher.db`, or starting unexported launcher activities
- Using unpublished `moveItem` or `removeItem` to delete home-screen items
- Play Store scraping, network-backed templates, cloud sync
- Auto-apply when an app is installed
- Widget folders as the main experience
- Apply support for other devices, other launchers, or other Pixel Launcher versions
- Play Store listing
- Subfolders

## Success criteria

On the connected Pixel 10 Pro XL (`mustang`, Android 17, Pixel Launcher 17 / versionCode 907):

1. Stow lists launchable apps and filters them by label or package name.
2. User can multi-select, including “select all current search matches.”
3. User can name a folder and save a `FolderPlan`.
4. At least one template (e.g. Google or Games) pre-fills a correct, editable app list from apps actually installed.
5. Review shows the queue. Apply is disabled until Accessibility is granted and the device profile matches.
6. After Apply, Pixel Launcher shows a real folder with that name containing the planned apps (verified by accessibility tree, and by workspace snapshot when Shizuku works).
7. Cancel mid-apply stops the queue and leaves already-created folders in place.

Merge detection against a live snapshot is a bonus path. Unverified Review still counts as success if the folder is created.

## Architecture

Working name: **Stow**. Package: `app.stow`. Sideloaded only in v1.

Pixel 10 Pro XL (`mustang`, Android 17, Pixel Launcher 17) is the only Apply target. Other devices may plan; Apply is gated on a shipped device profile.

```
┌─────────────────────────────────────────┐
│  Stow (planner)                         │
│  search · multi-select · name · templates│
└───────────────┬─────────────────────────┘
                │ FolderPlan (name + packages)
     ┌──────────┴──────────┐
     ▼                     ▼
 WorkspaceReader      FolderApplier
 (Shizuku / ADB)      (Accessibility)
 reads live layout    drives Pixel Folder Creator
 future: moveItem     = real native folders
     └──────────┬──────────┘
                ▼
        Pixel Launcher
```

### Catalog

Every launchable activity (`MAIN` / `LAUNCHER`). Fields: label, icon, package, activity class, `ApplicationInfo.category`. No Play Store network calls.

Requires `QUERY_ALL_PACKAGES`.

### Planner

The product. Builds one or more `FolderPlan`s. Does not touch the home screen.

### WorkspaceReader (Shizuku)

Runs as the shell user via Shizuku (or a one-time wireless debugging / ADB bootstrap). Calls Pixel’s published App Functions:

- `getCurrentWorkspace` — screens, hotseat, folders, folder members
- `getInstalledApps` — cross-check the catalog

`removeItem` is not called in v1.

If invocation fails (current factory bug on `cmd app_function`), Review is marked **unverified**. Apply still proceeds; merge detection is off.

### FolderApplier (Accessibility)

v1 write path. After confirm, walks Pixel’s own UI using a Pixel 10 Pro XL profile (node texts, timeouts, hover dwell). Idle except during Apply. Does not read keystrokes, notifications, or other apps.

### Privileges

| Capability | Grant | Required for |
|---|---|---|
| See all apps | `QUERY_ALL_PACKAGES` at install | Planner |
| Read home layout | Shizuku or wireless debugging | Smart apply, merge, dry-run |
| Create native folders | Accessibility toggle | Apply |
| Most-used template | `PACKAGE_USAGE_STATS` | That template only |
| Neither Shizuku nor Accessibility | — | Planner still works; Apply disabled |

## FolderPlan

| Field | Meaning |
|---|---|
| `id` | Stable local id |
| `name` | Folder title Pixel will show. Required. Never “Unnamed folder.” |
| `apps` | Ordered list of launchable components (`package` + activity) |
| `templateId` | Optional origin (`google`, `finance`, `games`, …) |
| `mergePolicy` | If a folder with that name already exists: **merge** (default), **skip**, or **replace** |

Many plans form an apply queue. Nothing is written until Review is confirmed.

### Merge policy

Evaluated against a workspace snapshot when one exists.

| Policy | If a folder with that name exists |
|---|---|
| **Merge** | Add only apps that are missing |
| **Skip** | Leave it; mark the plan skipped |
| **Replace** | Same as merge in v1. Do not remove extra apps already in the folder |

No snapshot → treat every plan as “create new.”

Uninstalled apps are dropped from the plan at Review with a warning. They do not abort the queue.

## Planner UX

### Search and select

- Search matches label **and** package name.
- Checkboxes for multi-select.
- “Select all matches” applies to the current query only, not the whole device.
- Filters: not in any plan yet; already on the home screen (hidden if no snapshot); unused / not on home.

### Naming

User types the name. Templates suggest one (“Google”, “Finance”, “Games”) that is editable before save. Empty names are rejected.

### Templates

Templates pre-fill a plan from apps already on the device. The user always sees the matched list and can uncheck before save.

| Template | How apps are chosen |
|---|---|
| Games, Social, Productivity, Maps, News, Video, Audio, Image, Accessibility | Android `ApplicationInfo.category` — same buckets Pixel Folder Creator already uses |
| Most used | Usage stats; template hidden if permission not granted |
| Google | `com.google.*` launchable apps plus a shipped allowlist of well-known Google apps whose package does not start with `com.google.` (starter set includes Gmail, Maps, YouTube). SDK-only packages with no launcher activity are never included |
| Finance | Shipped package allowlist in the APK (starter set includes Citi, PayPal, Cash App, and other banks already installed on this Pixel when we fill the list). User can add any package to the current plan; a full allowlist editor is not v1 |
| Other | Launchable apps with no category and not claimed by Google or Finance |

Collections-style grouping **is** these templates. It is not a live Play Collections widget clone.

### Screens

1. **Home** — saved plans, template grid, setup strip (Accessibility / Shizuku: on, off, or not needed for planning).
2. **New / from template** — suggested name, matched apps, search + multi-select, save.
3. **Plan detail** — reorder, rename, merge policy, **Apply this** or **Add to queue**.
4. **Review** — dry-run against the live workspace when Shizuku is up (“Finance already exists (4 apps) → will merge 3 new”). Confirm is the only action that starts Accessibility.

### Out of planner v1

Folders inside folders, auto-apply on install, cloud sync, Play scraping, special-casing Pixel’s built-in Google folder (it is just another existing folder via merge policy).

## Apply

Review is the only writer.

### Preconditions

1. Queue is confirmed: names, app counts, merge vs skip vs replace.
2. Device profile is Pixel 10 Pro XL / Pixel Launcher 17. Otherwise Apply is disabled; planning still works.
3. Accessibility is on. Otherwise Apply is disabled; setup screen only.
4. Snapshot the workspace if Shizuku is connected. On failure, Review says **unverified** and Apply continues without merge detection.
5. Drop apps that are no longer installed. Warn, do not abort the queue.

### Creation order (per plan)

Folder Creator and Organizer cannot be started by component — not even from shell. Apply is a **UI profile**, not a database write.

1. **Folder Creator path** — if the accessibility tree exposes the create-folder / topic-picker surface (name field, app checklist, Add), set the name, tick planned apps, tap Add.
2. **Gesture fallback** — official Pixel gesture: two planned apps on the current home page, drag one onto the other with hover dwell, open the folder, set the name, add the rest from the drawer or the folder’s manage-apps control if present. If Stow had to park an icon on the home page to start the folder, that icon must end up inside the folder, not duplicated on the page.

After each plan, if Shizuku is up, snapshot again and require: a folder with that name exists and contains the planned packages. That check is what lets Stow say “done.”

### While running

- Screen on, Pixel Launcher in front. Otherwise wait or fail that plan. No blind taps.
- Overlay: “Stow is creating **Finance** (3 of 12). Tap to cancel.”
- Cancel stops the queue. Already-created folders stay. No rollback.
- One retry if a node disappears. Then that plan fails and the next runs.
- Accessibility service is idle except during Apply.

### Failures

| Situation | Behavior |
|---|---|
| Accessibility off | Apply disabled; setup screen |
| Shizuku off | Plan + apply work; Review unverified; no merge detection |
| Wrong launcher / breaking OTA | Apply disabled until a new profile ships |
| User touches cancel overlay or takes over | Cancel queue |
| Partial queue | Summary: created / merged / skipped / failed, per folder |

If native apply fails, the result summary may offer **pin a Stow shortcut** for that one folder (opens the plan in-app). That is an explicit last resort, never the default, and not a home-screen folder widget product.

### Out of apply v1

Writing `launcher.db`, unpublished `moveItem`, deleting icons, applying with the screen off, other launchers.

## Testing

v1 is successful when the success criteria above hold on this Pixel 10 Pro XL.

| Layer | What | Where |
|---|---|---|
| Catalog / templates | Category buckets, Google publisher rules, Finance allowlist, select-all-matches scope | JVM unit tests |
| FolderPlan / merge | Merge adds only missing packages; skip is a no-op; replace == merge; uninstalled apps dropped with warning | JVM unit tests |
| Workspace JSON | Parse `WorkspaceSpec` / folder `items` from fixtures captured on this phone | JVM unit tests |
| Device profile | Pixel 10 Pro XL + launcher version gate; unknown device → Apply off, planner on | JVM unit tests |
| Apply on device | Instrumented run on `mustang`: create a throwaway folder, assert via accessibility tree and (if Shizuku works) a snapshot, then the user deletes it | Real Pixel, not emulator |

Emulator is not a substitute for Apply.

## v1 cut

**In**

- Planner: search, multi-select, naming, templates (Pixel categories + Google + Finance + Most used)
- Multiple plans and an apply queue
- Accessibility apply (Folder Creator path, then gesture fallback)
- Shizuku workspace read when it works; unverified Review when it does not
- Setup strip, cancel overlay, per-folder result summary
- Sideload debug APK over ADB (same install pattern as GrokHeavy)

**Out**

- Other phones/launchers as Apply targets
- Root, `launcher.db`, unpublished `moveItem`
- Deleting apps from existing folders
- Play scraping, network templates, cloud sync
- Auto-apply on install
- Widget folders as the main experience
- Play Store listing / running as a privileged Gemini caller

**Later, not now:** extra device profiles, `moveItem` when published, a home-screen folder widget, a Finance allowlist editor.

## Implementation notes (for the plan, not extra scope)

- New repo at `Stow/` (this document’s project). Not an add-on to GrokHeavy.
- minSdk high enough for Pixel 10 (API 35+ is fine; this device is API 37).
- Compose + Material 3.
- Local persistence: DataStore JSON for saved `FolderPlan`s. No Room in v1.
- Accessibility service declared with `canPerformGestures` and a user-facing explanation that it runs only during Apply.
- Shizuku is optional at runtime; the app starts without it.

## Device facts used in this spec

Captured from the user’s Pixel 10 Pro XL on 2026-08-18:

- Product `mustang`, model Pixel 10 Pro XL, Android 17 (SDK 37), build `CP2A.260805.005`
- Default HOME: `com.google.android.apps.nexuslauncher/.NexusLauncherActivity`
- Launcher versionName 17, versionCode 907, apk `/system_ext/priv-app/NexusLauncherRelease/NexusLauncherRelease.apk`
- Display 1344×2992, density 480 (override 330)
- Non-exported: `com.android.launcher3.organizer.creation.screen.ui.foldercreator.FolderCreatorActivity` (`com.android.launcher3.FOLDER_CREATION`)
- Non-exported: `com.android.launcher3.organizer.creation.screen.ui.OrganizerActivity` (`com.android.launcher3.ORGANIZER`)
- Published App Functions as listed in Goal
- `cmd app_function` exists; `execute-app-function` for `getCurrentWorkspace` returned AppFunctionException code 3000 (cannot instantiate `WorkspaceAppFunctions`)
