# Aloy Plan – app design

| | |
|---|---|
| Date | 2026-12-18 |
| Source of truth | `/home/user/aloy-calisthenics-plan.md` (my 8-week plan) |
| Status | Draft, not approved |

All numbers, exercise instructions and safety notes come from the plan. The app adds no exercise content of its own.

## Why

- I have an 8-week calisthenics plan as a text file.
- I want to train with my phone next to the mat and not search through the text.
- I want the log to fill itself.
- I do not want to keep the progression rules in my head.
- I get exhausted easily. The plan is careful on purpose, and the app must be just as careful.

## Goals

| # | Goal |
|---|---|
| 1 | Run a strength session from the phone, one exercise at a time |
| 2 | Log reps per set, variant, resistance and next-day state as a side effect |
| 3 | Suggest steps up and steps down by the plan's rules |
| 4 | Log a walk in two taps |

## Out of scope

- Accounts, sync, any network access (no internet permission)
- Other plans, a plan editor
- Videos, body measurements, calories, weight tracking
- iOS, desktop, tablet layout
- Importing exported data (version 1)
- The steps after week 8, other than as read-only text

## Must never happen

| Never | Reason |
|---|---|
| Streaks, badges, red counters, "missed" markers | A skipped session is not a failure and must not look like one |
| Notifications that tell me to train | No pressure |
| Automatic progression | The app suggests, I decide. One tap to decline, no repeat that week |
| A step-up suggestion after a bad next day | Core safety rule of the plan |
| Medical-sounding verdicts | The app quotes the plan's notes and diagnoses nothing |

## Decisions

| Topic | Decision | Source |
|---|---|---|
| Platform | Native Android, Kotlin, Jetpack Compose | Me |
| UI language | English | Me |
| UI toolkit | Material 3, light and dark by system setting | Default |
| Storage | Room, on device only; Android device backup left on | Default |
| Code layout | One UI module, one pure Kotlin module for the plan rules | Default |
| Android version | Minimum 8.0 (API 26), target current stable | Default |
| Name | "Aloy Plan", package `app.aloyplan` | Default |
| Tone | Calm, plain, second person, no exclamation marks | Default |
| Build | Debug APK from a cloud workspace without phone or emulator; I install and try it | Constraint |

"Default" means I have not chosen it myself and can change it.

## Approaches considered

| # | Approach | For | Against | Result |
|---|---|---|---|---|
| 1 | Native Android with Compose | Standard, least work for a phone-only app | UI cannot be viewed in the workspace | Chosen |
| 2 | Compose Multiplatform (Android + desktop) | UI could be run in the workspace and on my NixOS machine | Much more scaffolding and build risk | Rejected |
| 3 | Android with XML layouts | Works | Older style, more code for the same result | Rejected |
| 4 | Web page in the phone browser | No install | No next-day notification; I want a Kotlin app | Rejected |

## Screens

### First start

| Question | Preset |
|---|---|
| Row with band or dumbbell | none |
| Two strength days, at least 48 h apart | Wednesday, Saturday |
| Next-day reminder | off |

All three can be changed later in settings.

### Today

```
Week 2 · second set is coming in

Today: strength session               about 20 min
  Chair squat        2 × 8
  Wall push-up       1 × 8
  ...
[ Start session ]

Suggestion: second set for chair squat and bridge
            (last session clean, next day fine)
[ Accept ]  [ Not now ]

[ + Log a walk ]
```

- Shows what is on today: strength session, walk offer, or "Nothing planned today".
- A session can be started on any day. If the last one is less than 48 h ago, the app says so in one sentence and still lets me decide.
- An open next-day question sits at the top as a card.
- "Week" counts in 7-day blocks from my first session. It is orientation only.

### Energy check (before each session)

| Answer | App offers |
|---|---|
| Good | Session as planned |
| Tired but otherwise fine | One set per exercise today, or the easier variant. "As planned" stays available |
| Very exhausted or ill | Advises skipping. "Train lightly anyway" stays available |

- If the next-day answer for the previous session is missing, it is asked here once. It can be skipped.
- A skipped session is stored as "skipped (exhausted)" and shown neutrally in the history.

### Session

| Step | Content |
|---|---|
| 1. Warm-up | The plan's four warm-up points as a list, then "Next" |
| 2. Exercises 1–5 | One screen per exercise, see sketch |
| 3. One-leg stand | Countdown, twice per side, started by tap. Field: hand on wall / fingertips / free |
| 4. Summary | The logged numbers. No praise, no points |

```
2 / 5   Wall push-up                  Set 1 of 2
Target: 8 reps
Variant: at the wall

        [ − ]   8   [ + ]

Still 2–3 clean reps in reserve?    ( Yes )  ( Barely )

▸ How to   ▸ Easier   ▸ Harder later

[ Set done ]             Stop exercise (pain / feeling unwell)
```

- The number starts at the target. I correct it to what I did.
- The reserve question appears once per exercise, after the last set.
- Rows: free text "band / weight". Push-ups: free text "surface". Both start with the last value.
- One-arm rows and dead bug: the number is per side.
- Rest timer after "Set done": 90 s preset, adjustable 60–180 s, can be skipped or extended. Short vibration at the end, no sound.
- "Stop exercise" shows the plan's note on pain, dizziness and feeling unwell, then moves on or ends the session.
- An interrupted session can be resumed the same day. After that it is stored as incomplete.

### Next day

- Question: "How are you today after training?"
- Answers: As usual / A bit more tired, within limits / Clear crash
- Optional note.
- Shown as a card on Today. Optional silent notification at a time I choose.
- The entry can be edited on day 2. The app does not ask again.

### Walk

- "+ Log a walk", pick minutes (preset: current target), done.
- Can be entered for past days.
- No fixed walk days. On days without a strength session, Today offers a walk. Nothing is ever due or open.

### History

- Table like the plan's log: date, sets per exercise ("8 / 8") with variant, balance, next-day state.
- Walks per week below.
- "Share as CSV".

### Plan

- Read-only text from the plan: starting point, load rule, progression rule, low sleep or energy, further path, progress without max test, source names.
- No links in version 1. I do not have the URLs at hand. Texts are set up so links can be added later.

## Rules

### State per exercise

| Field | Start |
|---|---|
| Variant | The plan's standard variant |
| Sets | 1 |
| Target reps | Chair squat 8, wall push-up 8, row 10, bridge 10, dead bug 5 per side |
| One-leg stand | 2 × 15 s per side |

| Exercise | Rep range |
|---|---|
| Chair squat | 6–10 |
| Wall push-up | 6–10 |
| Row | 8–12 |
| Bridge | 8–12 |
| Dead bug | 4–6 per side |
| One-leg stand | 15–25 s, later up to 30 s |

### Suggestions

Computed after a completed session, shown on Today before the next one. Checked in this order:

| # | Rule | Condition | Suggestion |
|---|---|---|---|
| 1 | Block | Last next-day answer is "Clear crash" | No step up. One suggestion to make every strength exercise one step easier: 2 sets → 1 set, else target −1 down to the range minimum, else easier variant |
| 1a | Doctor note | Two "Clear crash" within the last four sessions | The plan's sentence about medical advice, shown once |
| 2 | Second set | Day 8 or later, last session complete, reserve "Yes" for that exercise | Second set for 2–3 exercises in plan order. The rest at least 7 days later. Target reps unchanged |
| 3 | One more rep | All sets reached the target, reserve "Yes" | Target +1, up to the range maximum |
| 4 | Harder variant | 2 sets, range maximum with reserve "Yes" in two sessions in a row | Next variant, target back to the range minimum |
| 5 | Step back | Range minimum not reached, or reserve "Barely" twice in a row | Make this exercise easier |

### Edge cases

| Case | Behaviour |
|---|---|
| Next-day answer missing | No step-up suggestion. State stays as it is |
| Entry later changed to "Clear crash" | Open step-up suggestions disappear. An accepted one gets an undo suggestion |
| End of block | After a later completed session followed by a next day without crash |
| Skipped session | Neutral. Triggers nothing, does not break "two sessions in a row" |
| Lightened session (tired) | Neutral. Does not count for rules 2–4, does not trigger rule 5 |
| Pace | At most one step up per exercise per session |
| Strength and walking | No walk suggestion in a week with a strength step up, and the other way round |
| Walk target | One target, start 15 min. +5 min is suggested when two weeks in a row each have at least two walks at target. Shorter walks do not count against it |
| One-leg stand | +5 s when both rounds on both sides reached the target. Not a strength step up |
| New variant too hard | Range minimum not reached → suggest going back to the previous variant |
| Manual change | I can set any state by hand in settings |
| Explanation | Every suggestion states its reason in one line ("10 reps twice with reserve") |

### Variant ladders

| Exercise | Ladder (easier → harder) |
|---|---|
| Chair squat | with hands → without hands → free squat |
| Push-up | wall → high fixed counter → lower surface (free text for height) |
| Dead bug | feet on floor → lower heels → with opposite arm |
| Row, bridge, anything above the last named step | Generic "a little harder" with the plan's hint. I describe the new step in free text |

### Tests

- The rules live in the pure Kotlin module.
- Every rule, the block and every edge case above has a unit test.

## Data

| Entity | Fields |
|---|---|
| Session | date, energy answer, status (complete / incomplete / lightened / skipped) |
| Set | exercise, variant, extra text, set number, reps or seconds, reserve |
| Next-day entry | session, answer, note |
| Walk | date, minutes |
| Exercise state | variant, sets, target |
| Settings | row type, strength days, reminder on/off and time, rest timer, walk target |
| Declined suggestions | suggestion, date |

## Left to the builder

- Internal structure: navigation, view models, schema details, library versions
- Visual details: colours, type, spacing. Requirement: calm, large, one-handed, little on screen at once
- How the next-day notification is implemented
- Wording of short UI texts, in the plan's tone
- Instructions and safety notes are taken from the plan as written

## Done when

| Check | Who |
|---|---|
| Debug APK builds in the workspace | Builder |
| Rule tests pass | Builder |
| APK installed and one full session run with it | Me |
