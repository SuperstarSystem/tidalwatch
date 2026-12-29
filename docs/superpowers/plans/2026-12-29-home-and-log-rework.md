# Home and Log rework, and flow that carries over

**Linear:** ALI-8177
**Planner:** planner-tidalwatch-1
**Epic:** ALI-6697
**Blocked by:** none
**Model:** opus/high
**Files:**
- android/**
- DESIGN.md

The user asked (29 Dec 2026) for a slider for flow, a clearer sign that a shark week is
being tracked, a tidier Log, less scrolling on Home, and "keeping current flow in mind when
the day rolls over, so if we mark "medium" it remembers that the next day so we can just
change it if needed". The Android app is the app now (the maintainer, 29 Dec 2026); the web app is retired and
is not a reference for this work. Everything needed is in this plan.

Read `CLAUDE.md`, `HANDOFF.md` section 2, `DESIGN.md` and `android/CONSTRAINTS.md` first.
Write American English in everything new.

## Goal

Home fits on one screen and says plainly whether a shark week is being tracked. Flow is
set with a slider. Log groups the symptoms. During a shark week a new day starts with
yesterday's flow, marked as carried until the user changes or keeps it.

## Decisions

| Topic | Decision | Why |
|---|---|---|
| Flow control | A slider with five stops in the order of `FlowLevel` (none, spotting, light, medium, heavy), with the five words under it, each tappable. Used on Home and on Log (one composable in `ui/common`). | The user's request. |
| Not logged | `flow == null` stays possible. The slider then shows no chosen stop (thumb at the start, track not filled, none of the words marked) and the words say nothing is chosen. Tapping the chosen word again clears the flow, as the chips did; on a day still marked carried the first tap on the chosen word keeps it (clears the mark) and the next one clears the flow. Choosing "none" from "not logged" must work though the thumb does not move. | "Not logged" and "none" are different facts (`DayLog`). |
| Screen reader | The slider's state is read as the flow's word, never a number or a percentage. Each word is a button with its own label. | `HANDOFF.md` section 9. |
| Home, symptoms | The symptom chips leave Home. In their place: one line "Feeling today: a, b, c" (or a line that nothing is picked yet) and a button "Add symptoms" that opens Log for today (the existing `HomeEvent.LogTapped`). | Less scrolling. |
| Home, "Log today" | Removed. "Add symptoms" is the way to Log from Home; the Log tab stays. | Home fits without scrolling. |
| When Home shows flow | Unchanged: the rule in `quickCardOf` (`QuickCard.flows`) decides whether the flow control shows. |  |
| Home fits | On a Pixel 6 (411 x 914 dp, less the status bar, the app's top bar and the navigation bar) at font scale 1.0, in every `HomeStatus`, with the flow control showing and without the Tips card, the start card, the heads-up banner, hints or a notice, Home's content is not taller than what is left. A test proves it. Otherwise it scrolls as now. | The user's request. |
| Tracking badge | While `HomeStatus.Active`: a badge "Tracking shark week" on the status card, with a slow pulse. No pulse when the phone asks for reduced motion (`ui/common/Motion.kt`). The badge is text, not color alone. | "Is it tracking" must be clear. |
| One main button | Home shows one main button: "Shark week ended" while a shark week is active, otherwise "Shark week started". They open the sheets they open today. "Add an earlier one" stays as a smaller action. | Only the one that fits is shown. |
| Log, symptom groups | Symptoms sit in folding groups: Body, Mood and mind, Energy and sleep, Your own. Each header shows the count of picked symptoms in it. A group with a picked symptom starts open; the others start closed; "Your own" holds the user's added names and "Add your own". The groups are a list in `:core` (`core/lists`), keyed by the stored symptom names, so stored data does not change. Body = cramps, bloating, back pain, headache, chest tenderness, nausea, skin breakouts; Mood and mind = low mood, irritable, anxious, dysphoria; Energy and sleep = tiredness, trouble sleeping, cravings; every other name in "Your own". Check the names against `core/lists` and report any that differ. | A tidier Log. |
| Carried flag | `DayLog` gets `carried: Boolean = false`. It is true only for a flow copied by the app and not yet changed or kept. | The mark has to survive a restart. |
| When flow is carried | A pure function in `:core` (`core/predict`), `carriedFlow(history, today): FlowLevel?`. It returns yesterday's flow only when all hold: a shark week is active today (`activeStart`), today is not its start day, today has no flow, yesterday has a flow other than none, **yesterday's flow is not itself still marked carried**, and no carry was already made for today (next rows). | The app carries over without being opened (next row), so without the last rule one tap could fill ten days nobody looked at. |
| Once a day | The date of the last carry is stored on the phone (the settings file; phone-bound like the last backup date, so not in the backup file and cleared by "Delete everything"). `CarryFlow` copies only when that date is not today, and stores today when it copies. | A flow the user cleared must not come back: an empty day is not kept (`DayLog.isEmpty`), so the day itself cannot remember. |
| Who carries | One use case in `:app` (`CarryFlow`). It does not queue itself: every caller runs it inside the save queue (`ui/common/Writes.kt`, `writes.write`; its mutex is not reentrant) and after `finishCutShortDelete()` (as `remind/ReminderWorker.kt` does). Callers: the date watch, started from `Opening`'s `onOpened` so it runs only with the app opened (`container.today` emits with no activity too); and `ReminderCheck`, inside the write it already holds and before it reads the history. It writes through `LogRepository.updateDay`, keeps today's symptoms and note, and does nothing when `carriedFlow` is null. The widget plan calls the same use case. | One rule, one place; no deadlock; a cut-short delete is never overtaken. |
| An end before a carried day | Setting or changing a shark week's end (`setEnd`, `changeSharkWeek`) removes, in the same transaction, the flow of every later day still marked carried (the day is dropped if nothing else is on it). | Otherwise today keeps a flow nobody logged. |
| Invariant | `asKept()` sets `carried` to false unless `hasFlow`. | A backup may say carried on a day with no flow. |
| Clearing the mark | Any flow pick for that day by the user (slider, a word, clearing), even of the same level, sets `carried = false`. So does "Keep it". Changing symptoms or the note does not. | A pick is the user looking at it. |
| What is shown | Under the slider on Home and on Log for a carried day: "Same as yesterday. Change it if today is different, or keep it." with "Keep it" as a button. No fin animation for the copy itself. | "Keep it" is a real button for TalkBack. |
| What counts | A carried flow counts as flow for the calendar, shark days, predictions and tips. "Logged today" (Home's `loggedToday` and the check-in reminder in `core/remind`) is true when the day has symptoms, a note, or a flow that is not marked carried. A day with only a carried flow is still a kept day. | The reminder asks the user to look; a copy is not a look. |
| Database | `day_log` gets `carried INTEGER NOT NULL DEFAULT 0`. Database version 2, a migration from 1, the exported schema, and a migration test (CONSTRAINTS "Database schema"). | Existing installs of 0.1.0 keep their logs. |
| Backup file | A carried day is written as `"carried": true` in the day's object (the key the retired web app's last version also wrote, so its backups still load) and read back; a file without the key reads as not carried; any other value than true reads as not carried, with no note. Write it only when true. The backup format version stays 2. The name goes in `BackupKeys.kt`. | A version 17 backup still loads here, and a 0.1.0 install ignores the key. Prove the second with the 0.1.0 reader's behavior (a test that an unknown key in a day is ignored already exists or is added). |
| Phone backup and "Delete everything" | Nothing new: the flag lives in the same table. | |

## Names other work relies on

- `core.predict.carriedFlow(history: History, today: LocalDate): FlowLevel?`
- `DayLog.carried`
- `CarryFlow` in `:app`, with one suspend function taking today's date. The widget plan calls it.
- `ui/common` flow slider composable, and the string resources for the five flow words (already there; do not duplicate).

## Tasks

### Task 1: Refresh and read

`git fetch origin`, merge `origin/main`. Read the files named above. Run `mise run check` to see it pass before any change.
### Task 2: The carried flag in core, the database and the backup file

`DayLog.carried`, `carriedFlow` with a test per rule above (each rule alone turns the
result to null), the check-in rule, the Room migration with its test, the backup key read
and written (tests: round trip, a file without it, a wrong value).
`mise run golden-check` compares `:core` with the retired web app and is not part of
`mise run check`; do not run it or change the golden data in this plan.

### Task 3: CarryFlow, and where it runs

The use case, run on the date becoming known or changing and in the reminder job. Tests:
it writes once, keeps symptoms and note, does nothing on the start day, does not chain
from a carried day, does not bring back a flow cleared the same day, a user pick or
"Keep it" clears the mark, an end set before a carried day removes its flow, the reminder
check does not deadlock and sees the carried day, and nothing runs before a cut-short
delete has finished.

### Task 4: The flow slider

The shared composable, on Home and Log, with the carried sentence and "Keep it".
Tests: every stop reachable by tap, drag and by the words; cleared by a second tap on the
chosen word; TalkBack state is the word; right-to-left layout keeps "none" at the start
side; "none" from "not logged"; the five words at the largest font on a 360 dp screen
(`LongWordsTest`). Pictures in every theme set the screenshot tests already cover.

### Task 5: Home

The badge, the one main button, the "Feeling today" line and "Add symptoms", no chips, no
"Log today", and the test that Home fits. Re-record Home's pictures.

### Task 6: Log's symptom groups

The group list in `:core`, the folding groups with counts, state kept across rotation.
A symptom in no group (an old own name) shows under "Your own". Re-record Log's pictures.

### Task 7: Words, DESIGN.md, and the whole check

Every new sentence in `strings.xml` with a translator's note; the wording guard passes.
`DESIGN.md`: the Home and Log sections, the carry-over rule in full, and one line that the web app is retired and the
Android app is the app (the maintainer, 29 Dec 2026). `android/CONSTRAINTS.md` where a
rule changed. `mise run check`, converge, merge review. Post the final pictures on the
issue.

## Traps

- The slider must not write on every pixel of a drag: write when the drag ends or a stop
  is tapped, and show the fin once.
- `updateDay` is the way to change a day (ALI-6741's notes); never read then save.
- Every Robolectric test starts `TidalWatchApp`; a use case started at app start must not
  write in tests that do not expect it. Give it the test clock.
- The never-show list and "shark week" apply to group names and the badge.
- Check by hand (list in the DONE message): the slider with TalkBack and with a real
  finger on the Pixel 6, the pulse with reduced motion on, Home's height on the Pixel 6.
