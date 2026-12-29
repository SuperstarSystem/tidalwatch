# Home-screen widget

**Linear:** ALI-8185
**Planner:** planner-tidalwatch-1
**Epic:** ALI-6697
**Blocked by:** ALI-8177
**Model:** opus/high
**Files:**
- android/**
- DESIGN.md

The user asked for "a simple home screen widget with basic logging" (29 Dec 2026), and the
maintainer moved it from "later" to wanted the same day. This plan builds on ALI-8177: its
`CarryFlow` use case, `carriedFlow`, and the one-button rule.

Read `CLAUDE.md`, `HANDOFF.md` section 2, `DESIGN.md` and `android/CONSTRAINTS.md` first.
Write American English in everything new.

## Goal

One widget for the phone's home screen that shows where things stand, lets the user set
today's flow with one tap, and leads to "started" or "ended". It shows nothing private
when the app lock is on.

## Decisions

| Topic | Decision | Why |
|---|---|---|
| Library | Jetpack Glance: `androidx.glance:glance-appwidget` and `glance-material3`, 1.2.0 (latest stable on Google's Maven on 29 Dec 2026; look it up again and take the newest stable). New shipped libraries, chosen by the planner and told to the maintainer on 29 Dec 2026 with the request for the widget: the dependency list, `verification-metadata.xml`, CONSTRAINTS "Dependencies". | Compose-style code, the current way to write widgets. |
| What it shows | The status line, in the same words Home's status card uses for each `HomeStatus` (one source for the words: Task 3 moves them out of the private Compose code in `ui/home/StatusCard.kt` into a function that takes a `Context`, as `ReminderTexts(context)` is, used by both; "Shark week day 3" while active; guesses stay worded as guesses). Today's flow as five tappable levels in a row, the chosen one marked. One button, "Shark week started" or "Shark week ended", by ALI-8177's rule. No symptoms, no note, no tips, no facts. | The user's request; a widget has no slider. |
| Flow tap | Writes today's flow at once through `LogRepository.updateDay`, as a user pick, by the same rules as ALI-8177's slider (on a carried day the chosen level's first tap keeps it, the next clears). The tap carries the day the widget was drawn for; the callback awaits `finishCutShortDelete()`, runs in the save queue (`writes.write`), and reads the lock and the date again: if the app is now locked or it is another day, it writes nothing and only redraws. | "Basic logging"; a wrong tap is undone with one more. |
| Start and end | The button opens the app on Home with the start or end sheet open; it writes nothing itself. The route in: one more boolean extra on the launch intent, read in `MainActivity` beside the one it reads today and held in `HeldForUnlock`; the app picks start or end from the state at that moment. A widget drawn before a lock was set leads to the lock screen first. | A start or an end changes predictions; a stray tap on a home screen should not. |
| Carried flow | A carried level is marked as such ("same as yesterday" in the content description and a visible mark that is not color alone). There is no "Keep it" on the widget; tapping the level keeps it. | Small surface. |
| App lock on | When the app lock is set (PIN or fingerprint/face), the widget shows only the app's name and "Open to see", and a tap opens the app. No status, no flow, no button, and nothing changes when the app is unlocked in front. Locked means: `LockStore.read()` gives a lock, or `LockStore.marked()` is true (logs restored without the lock file: the app locks then, `lock/LockKeeper.kt`), or either cannot be read. Read only; never call `LockKeeper.read()`, which changes the mark. | "Private by default": a home screen is seen by others, and the lock is the user saying so. Planner's decision, 29 Dec 2026; the maintainer may change it. |
| Logs unreadable | If the logs or settings cannot be read, the widget shows "Open to see" too. It never shows a failure sentence. Read with `logs.read()`; the `history` flow may wait forever. | |
| Where it can sit | Home screen only (`widgetCategory="home_screen"`), not the lock screen. | The same reason as the lock row. |
| The picker's preview | Made-up content that shows no real data: the "no start yet" status. | The picker is shown before any choice. |
| Size | One widget, resizable. Default 4x2 cells. Under 250 dp wide or under 110 dp tall: the status line only. From 250 x 110 dp: the flow row under it (five targets of 48 dp, DESIGN.md). From 250 x 170 dp: the button in a third row. Use Glance's responsive sizes with these breakpoints. | Simple. |
| Colors | The app's theme as chosen in Settings (also "Match my wallpaper"), light and dark by the phone. Contrast as CONSTRAINTS "Contrast". | It should look like the app. |
| Refreshing | The widget is redrawn after every change to the logs, the settings that affect it (theme, language), and the lock being set or removed; and when the day changes. On the day change it first runs `CarryFlow` (inside the save queue, after `finishCutShortDelete()`). A flow set on the widget does not start an automatic backup; that still happens when the app next leaves the screen. Say so in DESIGN.md. | |
| Day change | No exact alarms, no new permission, no network. Task 2 finds the way by experiment and current Android documentation; candidates: a WorkManager job aimed just after midnight and re-aimed each run (the reminder job's pattern, CONSTRAINTS "The reminder job"), and the provider's `updatePeriodMillis`. The bar: with the phone asleep over midnight, the widget is right within a minute of the screen turning on, on API 36 and 37. If nothing meets it, stop and ask the planner with the measurements. | A stale "day 3" is a wrong statement. |
| Process start | A widget tap or refresh may start the app's process with no activity. `AppContainer` must come up for it without touching the lock's state, starting the tips request, or showing anything. During the phone's own backup the process has no `TidalWatchApp` (`remind/ReminderWorker.kt`): the receiver and the callbacks do nothing then. |
| Package | A top-level package `widget` in `:app`, beside `remind` and `lock`; `ui` may not use `lock`, `data` or `remind` (CONSTRAINTS, architecture rules). Add it to the rules. | |
| Permissions | No new permission: the permissions test stays as it is. The merged release manifest gains the widget's receiver and Glance's own components (activities, receivers and a service guarded by `BIND_REMOTEVIEWS`); list them in the issue and in CONSTRAINTS, and remove any that the widget does not need if Glance's documentation allows. | CONSTRAINTS "Permissions". |
| Words | All in `strings.xml` with translator's notes; the wording guard covers the widget's texts and its picker description. | |

## Tasks

### Task 1: Refresh and read

`git fetch origin`, merge `origin/main`, `mise run check`. Read ALI-8177's merged code:
`CarryFlow`, `carriedFlow`, Home's button rule, the status words.

### Task 2: Experiments, written into the issue before building

1. Glance 1.2.0 (or newer stable) in the shrunk release build: builds, starts, the merged
   manifest's permissions unchanged, APK size before and after.
2. The day change: measure each candidate against the bar above on
   `tidalwatch-pixel10-api37` and `tidalwatch-pixel6-api36` (ask the coordinator for the
   emulator first).
3. Testing: whether Glance's unit-test artifact (`glance-appwidget-testing`) under
   Robolectric can assert the widget's content, and whether a picture of it can be recorded
   with the screenshot tests. If no picture is possible, emulator screenshots go on the
   issue and under "check by hand".

### Task 3: The widget's state, in plain Kotlin

A `WidgetState` (locked or unreadable; else status, today's flow, carried, which button)
built by one function from history, settings, lock record and today. Share the status
logic with `homeState`; do not copy it. Tests for every `HomeStatus`, locked, unreadable,
carried.

### Task 4: The widget

Glance widget, receiver, provider info, sizes, colors, the taps (flow write; open the app
with the sheet), the picker preview. Tests by Task 2's finding: content per state, a flow
tap writes once and clears the carried mark, locked shows nothing private, TalkBack labels.

### Task 5: Refreshing and the day change

Redraw on the changes listed above, the day-change mechanism from Task 2, and `CarryFlow`
before the redraw. Tests: each trigger redraws; with no widget placed, nothing is
scheduled; after "Delete everything" the widget shows "no start yet".

### Task 6: Words, documents, the whole check

`DESIGN.md`: the widget line becomes a section (what it shows, the lock rule, home screen
only, the day change). `android/CONSTRAINTS.md`: the widget's rules and the day-change
finding. `android/INSTALLING.md` if it lists what to try. `mise run check`, converge,
merge review. Pictures or screenshots on the issue.

## Traps

- Glance redraws from its own worker; do not read the database on the main thread in the
  receiver.
- A widget's process may be killed between taps; state comes from the stores every time.
- The widget lives outside the app's window: "Hide in recent apps" does not cover it,
  which is why the lock row exists. Say so in DESIGN.md.
- Language: the widget follows the app's language rules (CONSTRAINTS "Languages"),
  right-to-left included; the flow row's order starts with "none" at the start side.
- Check by hand (list in the DONE message): on the Pixel 6, place, resize and remove the
  widget; a flow tap; the button; the locked form after setting a lock; over a real midnight; TalkBack;
  "Match my wallpaper"; the launcher's picker preview.
