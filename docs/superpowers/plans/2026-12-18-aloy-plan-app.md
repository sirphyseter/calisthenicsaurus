# Aloy Plan App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the Android app "Aloy Plan" that runs my 8-week calisthenics plan: guided sessions, automatic log, rule-based suggestions.

**Architecture:** Two Gradle modules. `:rules` is pure Kotlin/JVM and holds the plan data, the suggestion engine, session flow logic and CSV export, all unit-tested. `:app` is the Android module with Room, Compose screens, view models and the next-day reminder; it maps database rows to `:rules` types and never decides a rule itself.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Room (KSP), Navigation Compose, WorkManager, JUnit 5 (`:rules`), JUnit 4 + Robolectric (`:app`).

**Spec:** `docs/superpowers/specs/2026-12-18-aloy-app-design.md`
**Plan text source:** `aloy-calisthenics-plan.md`

## Global Constraints

| Constraint | Value |
|---|---|
| Repo | `/home/user/aloy-plan`, new git repo |
| App name / package | "Aloy Plan" / `app.aloyplan` |
| minSdk / compileSdk / targetSdk | 26 / 36 / 36 |
| JDK / Gradle | 21 (installed) / 8.14.3 via wrapper |
| UI language | English only, second person, calm, no exclamation marks |
| Permissions | No `INTERNET`. `POST_NOTIFICATIONS` only |
| Storage | Room on device, `android:allowBackup="true"` |
| Theme | Material 3, light and dark by system setting |
| Forbidden UI | Streaks, badges, red counters, "missed" markers, praise, points, train-now notifications |
| Suggestions | Never applied without a tap on "Accept". "Not now" hides the suggestion for the rest of that plan week |
| Exercise content | Only what `aloy-calisthenics-plan.md` contains, copied as written |
| Docs | English, tables and bullets, written from my perspective |
| Environment | No phone, no emulator. Outbound HTTPS goes through a proxy; on TLS or 403 errors read `/root/.ccr/README.md` |

Starting version pins (spec leaves versions to the builder; if one does not resolve, take the nearest stable version that does and note it in the commit message):

| Library | Version |
|---|---|
| Android Gradle Plugin | 8.11.1 |
| Kotlin / KSP | 2.2.0 / 2.2.0-2.0.2 |
| Compose BOM | 2025.06.01 |
| Room | 2.7.2 |
| Navigation Compose | 2.9.1 |
| Lifecycle | 2.9.1 |
| WorkManager | 2.10.2 |
| Robolectric | 4.15.1 |
| JUnit 5 | 5.13.2 |

## Review Focus

| # | Condition | Expected behaviour | Pinned in |
|---|---|---|---|
| 1 | App is killed or the screen rotates in the middle of a session or a rest timer | Session resumes at the same set; the timer shows the true remaining time | Task 2 (`resumePoint`, `restRemaining`), Task 8 |
| 2 | A session runs across midnight, or the phone changes time zone | The session keeps its start date; the next-day question belongs to start date + 1 | Task 2 (`nextDayDue`), Task 5 |
| 3 | I log 0 reps, or stop the first exercise for pain | No crash, no step-up from that exercise, no step-back from a stopped exercise | Task 3, Task 4 |
| 4 | I set an exercise state by hand to a value outside the plan | Sets clamp to 1–2, target clamps to the rep range, rung never below 0 | Task 2 (`clampState`) |
| 5 | I log a walk with 0 minutes, an absurd length, or a future date | Entry is rejected: minutes 1–300, date not after today | Task 2 (`validateWalk`), Task 7 |

## File Structure

```
aloy-plan/
  settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml, gradlew
  aloy-calisthenics-plan.md
  docs/superpowers/{specs,plans}/...
  rules/src/main/kotlin/app/aloyplan/rules/
    Plan.kt            exercise specs, ranges, ladders, start values, constants
    Model.kt           states, records, enums
    Calendar.kt        planWeek, todayKind, isWithin48h, nextDayDue
    Guards.kt          clampState, validateWalk
    SessionFlow.kt     plannedSession, resumePoint, restRemaining
    Suggestions.kt     Suggestion types, suggest()
    Apply.kt           applySuggestion()
    HistoryCsv.kt      historyCell, historyCsv
  rules/src/test/kotlin/app/aloyplan/rules/
    Fixtures.kt, CalendarTest.kt, GuardsTest.kt, SessionFlowTest.kt,
    StepUpTest.kt, StepDownTest.kt, WalkAndBalanceTest.kt, ApplyTest.kt, HistoryCsvTest.kt
  app/src/main/
    AndroidManifest.xml
    kotlin/app/aloyplan/
      AloyApp.kt, MainActivity.kt
      data/   Entities.kt, Daos.kt, AloyDatabase.kt, Mappers.kt, PlanRepository.kt
      content/PlanContent.kt
      ui/     theme/Theme.kt, AppNav.kt
              onboarding/, today/, session/, history/, plantext/, settings/
              (one Screen.kt and one ViewModel.kt per folder)
      reminder/NextDayReminder.kt
  app/src/test/kotlin/app/aloyplan/
    MappersTest.kt, RepositoryTest.kt, SmokeTest.kt
```

---

### Task 1: Workspace and empty app

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `.gitignore`, `local.properties` (ignored)
- Create: `rules/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/kotlin/app/aloyplan/MainActivity.kt`, `AloyApp.kt`, `ui/theme/Theme.kt`
- Create: `rules/src/test/kotlin/app/aloyplan/rules/SanityTest.kt`
- Copy: `/home/user/aloy-calisthenics-plan.md`, `/home/user/docs/` into the repo

**Interfaces:**
- Produces: modules `:rules` (plugin `org.jetbrains.kotlin.jvm`, JUnit 5) and `:app` (depends on `:rules`); commands `./gradlew :rules:test` and `./gradlew :app:assembleDebug`

- [ ] **Step 1: Install the Android SDK to `/opt/android-sdk`**

Download command-line tools from `https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip`, unpack to `/opt/android-sdk/cmdline-tools/latest`, then:

```bash
yes | /opt/android-sdk/cmdline-tools/latest/bin/sdkmanager --licenses
/opt/android-sdk/cmdline-tools/latest/bin/sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

Expected: `ls /opt/android-sdk/platforms` prints `android-36`.

- [ ] **Step 2: Create the repo and Gradle skeleton**

`git init /home/user/aloy-plan`, `gradle wrapper --gradle-version 8.14.3`, version catalog with the pins above, `local.properties` with `sdk.dir=/opt/android-sdk`, `.gitignore` with `local.properties`, `build/`, `.gradle/`. `gradle.properties`: `org.gradle.jvmargs=-Xmx3g`, `android.useAndroidX=true`.

- [ ] **Step 3: Write `SanityTest.kt` with one test `assertEquals(4, 2 + 2)` and run it**

Run: `./gradlew :rules:test`
Expected: BUILD SUCCESSFUL, 1 test passed.

- [ ] **Step 4: Add the empty app**

`MainActivity` shows the text "Aloy Plan" inside `AloyTheme` (Material 3, `dynamicColor = false`, light and dark schemes). Manifest: label "Aloy Plan", `allowBackup="true"`, no permissions yet.

- [ ] **Step 5: Build**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL, `app/build/outputs/apk/debug/app-debug.apk` exists.

- [ ] **Step 6: Copy docs and commit**

```bash
cp /home/user/aloy-calisthenics-plan.md . && cp -r /home/user/docs .
git add -A && git commit -m "Set up Gradle project with rules and app modules"
```

---

### Task 2: Plan data, models, calendar, guards, session flow

**Files:**
- Create: `rules/.../Plan.kt`, `Model.kt`, `Calendar.kt`, `Guards.kt`, `SessionFlow.kt`
- Test: `Fixtures.kt`, `CalendarTest.kt`, `GuardsTest.kt`, `SessionFlowTest.kt`
- Delete: `SanityTest.kt`

**Interfaces (produced):**

```kotlin
// Model.kt
enum class ExerciseId { CHAIR_SQUAT, WALL_PUSH_UP, ROW, GLUTE_BRIDGE, DEAD_BUG }
enum class Energy { GOOD, TIRED, EXHAUSTED }
enum class SessionStatus { COMPLETE, INCOMPLETE, LIGHTENED, SKIPPED }
enum class NextDay { AS_USUAL, MORE_TIRED, CRASH }
enum class Reserve { YES, BARELY }
data class ExerciseState(val id: ExerciseId, val rung: Int, val rungLabel: String?, val sets: Int, val target: Int)
data class PlanState(val exercises: Map<ExerciseId, ExerciseState>, val balanceSeconds: Int, val walkMinutes: Int)
data class ExerciseResult(val id: ExerciseId, val rung: Int, val sets: Int, val target: Int,
                          val reps: List<Int>, val reserve: Reserve?, val stopped: Boolean)
data class BalanceResult(val targetSeconds: Int, val seconds: List<Int>)   // up to 4 entries
data class SessionRecord(val date: LocalDate, val status: SessionStatus, val results: List<ExerciseResult>,
                         val balance: BalanceResult?, val nextDay: NextDay?)
data class WalkRecord(val date: LocalDate, val minutes: Int)

// Plan.kt
data class RepRange(val min: Int, val max: Int)
data class ExerciseSpec(val id: ExerciseId, val name: String, val range: RepRange, val startTarget: Int,
                        val ladder: List<String>, val startRung: Int, val perSide: Boolean)
object Plan {
    val exercises: List<ExerciseSpec>              // plan order
    fun spec(id: ExerciseId): ExerciseSpec
    fun label(state: ExerciseState): String        // rungLabel ?: ladder[rung] ?: "custom"
    fun initialState(): PlanState
    const val SECOND_SET_FROM_DAY = 8
    const val SECOND_BATCH_GAP_DAYS = 7
    const val BALANCE_START = 15; const val BALANCE_STEP = 5; const val BALANCE_MAX = 30
    const val WALK_START = 15;    const val WALK_STEP = 5
}

// Calendar.kt
enum class TodayKind { STRENGTH, WALK_OFFER, NOTHING }
fun planWeek(firstSession: LocalDate?, today: LocalDate): Int            // 1-based, 0 before the first session
fun todayKind(today: LocalDate, strengthDays: Set<DayOfWeek>, sessionToday: Boolean, walkToday: Boolean): TodayKind
fun isWithin48h(lastSessionStart: LocalDateTime?, now: LocalDateTime): Boolean
fun nextDayDue(sessionDate: LocalDate, today: LocalDate): Boolean       // true from sessionDate + 1 on
fun estimatedMinutes(state: PlanState): Int                              // 20 if every exercise has 1 set, else 30

// Guards.kt
fun clampState(state: ExerciseState): ExerciseState
fun validateWalk(date: LocalDate, minutes: Int, today: LocalDate): Boolean

// SessionFlow.kt
data class PlannedExercise(val id: ExerciseId, val rung: Int, val rungLabel: String?, val sets: Int, val target: Int)
enum class LightenChoice { AS_PLANNED, ONE_SET, EASIER_VARIANT }
fun plannedSession(state: PlanState, choice: LightenChoice): List<PlannedExercise>
data class LoggedExercise(val id: ExerciseId, val reps: List<Int>, val reserve: Reserve?, val stopped: Boolean)
sealed interface SessionStep {
    data object WarmUp : SessionStep
    data class ExerciseSet(val index: Int, val setNumber: Int) : SessionStep   // both 0-based / 1-based: index 0-based, setNumber 1-based
    data class ReserveQuestion(val index: Int) : SessionStep
    data class Balance(val round: Int, val leftSide: Boolean) : SessionStep    // round 1..2
    data object Summary : SessionStep
}
fun resumePoint(planned: List<PlannedExercise>, logged: List<LoggedExercise>, warmUpDone: Boolean, balanceLogged: Int): SessionStep
fun restRemaining(endsAtMillis: Long, nowMillis: Long): Int               // seconds, never below 0
```

Plan data (exact values):

| id | name | range | start target | ladder | start rung | per side |
|---|---|---|---|---|---|---|
| CHAIR_SQUAT | Chair squat | 6–10 | 8 | "with hands if needed", "without hands", "free squat" | 0 | no |
| WALL_PUSH_UP | Wall push-up | 6–10 | 8 | "at the wall", "high fixed counter", "lower surface" | 0 | no |
| ROW | Row | 8–12 | 10 | "standard" | 0 | no (UI notes "per side" for dumbbell) |
| GLUTE_BRIDGE | Glute bridge | 8–12 | 10 | "standard" | 0 | no |
| DEAD_BUG | Simplified dead bug | 4–6 | 5 | "feet on floor", "lower heels", "with opposite arm" | 1 | yes |

Behaviour notes:
- `plannedSession`: `ONE_SET` sets every `sets` to 1. `EASIER_VARIANT` lowers `rung` by 1 where `rung > 0` and clears `rungLabel`; other fields unchanged.
- `resumePoint` order: WarmUp → for each exercise its sets, then ReserveQuestion → Balance (1,left), (1,right), (2,left), (2,right) → Summary. A stopped exercise is skipped entirely, including its reserve question.
- `clampState`: `sets` to 1..2, `target` to the spec's range, `rung` to `>= 0`.
- `validateWalk`: `minutes in 1..300 && !date.isAfter(today)`.

- [ ] **Step 1: Write `Fixtures.kt`**

```kotlin
val D0: LocalDate = LocalDate.of(2027, 1, 6)                      // a Wednesday, first session
fun day(n: Int): LocalDate = D0.plusDays(n.toLong() - 1)          // day(1) == D0
fun st(id: ExerciseId, rung: Int = Plan.spec(id).startRung, sets: Int = 1, target: Int = Plan.spec(id).startTarget) =
    ExerciseState(id, rung, null, sets, target)
fun res(s: ExerciseState, vararg reps: Int, reserve: Reserve? = Reserve.YES, stopped: Boolean = false) =
    ExerciseResult(s.id, s.rung, s.sets, s.target, reps.toList(), reserve, stopped)
fun clean(state: PlanState): List<ExerciseResult>                 // every exercise: all sets at target, reserve YES
fun session(date: LocalDate, results: List<ExerciseResult>, status: SessionStatus = SessionStatus.COMPLETE,
            nextDay: NextDay? = NextDay.AS_USUAL, balance: BalanceResult? = null) =
    SessionRecord(date, status, results, balance, nextDay)
```

- [ ] **Step 2: Write the failing tests**

| Test | Call | Expected |
|---|---|---|
| `planWeek_beforeFirstSession` | `planWeek(null, D0)` | 0 |
| `planWeek_sevenDayBlocks` | `planWeek(D0, day(1))`, `day(7)`, `day(8)`, `day(15)` | 1, 1, 2, 3 |
| `todayKind_strengthDayOpen` | Wednesday, days {WED, SAT}, no session, no walk | STRENGTH |
| `todayKind_strengthDayDone` | same, session today | WALK_OFFER |
| `todayKind_restDayWalked` | Thursday, walk today | NOTHING |
| `within48h` | last 2027-01-06T18:00, now 2027-01-08T17:59 / 18:00; last null | true / false; false |
| `nextDayDue_acrossMidnight` | `nextDayDue(D0, D0)`, `nextDayDue(D0, D0+1)`, `nextDayDue(D0, D0+5)` | false, true, true |
| `estimatedMinutes` | initial state; initial with CHAIR_SQUAT sets 2 | 20; 30 |
| `clamp_outOfRange` | CHAIR_SQUAT rung −2, sets 5, target 40 | rung 0, sets 2, target 10 |
| `clamp_low` | ROW sets 0, target 1 | sets 1, target 8 |
| `validateWalk_bounds` | minutes 0 / 1 / 300 / 301 today; 15 tomorrow | false / true / true / false; false |
| `initialState_values` | `Plan.initialState()` | targets 8, 8, 10, 10, 5; all sets 1; DEAD_BUG rung 1; balance 15; walk 15 |
| `planned_oneSet` | state with two exercises at 2 sets, `ONE_SET` | every `sets == 1`, targets unchanged |
| `planned_easierVariant` | initial, `EASIER_VARIANT` | DEAD_BUG rung 0; CHAIR_SQUAT rung 0 (unchanged) |
| `resume_start` | nothing logged, warm-up not done | `WarmUp` |
| `resume_midExercise` | exercise 0 has 2 sets planned, 1 logged | `ExerciseSet(0, 2)` |
| `resume_reserveQuestion` | exercise 0 all sets logged, reserve null | `ReserveQuestion(0)` |
| `resume_skipsStopped` | exercise 0 stopped with 0 reps logged | `ExerciseSet(1, 1)` |
| `resume_balance` | all 5 done, balanceLogged 1 | `Balance(1, leftSide = false)` |
| `resume_summary` | all done, balanceLogged 4 | `Summary` |
| `restRemaining_neverNegative` | ends 90 000, now 30 000 / 95 000 | 60 / 0 |

- [ ] **Step 3: Run `./gradlew :rules:test`** — Expected: compilation fails, symbols missing.
- [ ] **Step 4: Implement the five files to the signatures and tables above.**
- [ ] **Step 5: Run `./gradlew :rules:test`** — Expected: all pass.
- [ ] **Step 6: Commit** — `git add rules && git commit -m "Add plan data, calendar, guards and session flow"`

---

### Task 3: Suggestion engine, step-ups

**Files:**
- Create: `rules/.../Suggestions.kt`
- Test: `StepUpTest.kt`

**Interfaces:**
- Consumes: everything from Task 2
- Produces:

```kotlin
enum class ChangeKind { SECOND_SET, REP, VARIANT, WALK, BALANCE, EASE }
data class AppliedChange(val date: LocalDate, val basedOnSession: LocalDate?, val kind: ChangeKind,
                         val before: ExerciseState?)            // before is null for WALK and BALANCE
data class Declined(val key: String, val date: LocalDate)

sealed interface Easing {
    data object BackToOneSet : Easing
    data class TargetMinusOne(val newTarget: Int) : Easing
    data class EasierVariant(val newRung: Int, val namedLabel: String?) : Easing
    data class Restore(val before: ExerciseState) : Easing
}
sealed interface Suggestion { val key: String; val reason: String
    data class AddSecondSet(val ids: List<ExerciseId>, override val reason: String) : Suggestion    // key "second-set"
    data class OneMoreRep(val id: ExerciseId, val newTarget: Int, override val reason: String) : Suggestion      // "rep:<id>"
    data class HarderVariant(val id: ExerciseId, val newRung: Int, val namedLabel: String?, override val reason: String) : Suggestion  // "variant:<id>"
    data class StepBack(val id: ExerciseId, val easing: Easing, override val reason: String) : Suggestion        // "back:<id>"
    data class EaseAll(val changes: Map<ExerciseId, Easing>, override val reason: String) : Suggestion           // "ease-all"
    data class LongerBalance(val newSeconds: Int, override val reason: String) : Suggestion                      // "balance"
    data class LongerWalk(val newMinutes: Int, override val reason: String) : Suggestion                         // "walk"
    data class DoctorNote(override val reason: String) : Suggestion                                              // "doctor"
}
data class RulesInput(val today: LocalDate, val sessions: List<SessionRecord>,   // ascending by date
                      val state: PlanState, val walks: List<WalkRecord>,
                      val applied: List<AppliedChange>, val declined: List<Declined>,
                      val doctorNoteDismissedOn: LocalDate?)
fun suggest(input: RulesInput): List<Suggestion>
```

Definitions used by all rules:

| Term | Definition |
|---|---|
| First session | Earliest session whose status is not SKIPPED |
| L | Latest session whose status is not SKIPPED |
| C | Latest session with status COMPLETE |
| Result "at current state" | `result.rung`, `result.sets`, `result.target` equal the exercise's current state, and `stopped == false` |
| Step-ups allowed | `L.nextDay` and `C.nextDay` are both non-null and not CRASH |
| Clean result | At current state, every entry in `reps` ≥ `target`, `reps.size == sets`, reserve YES |

Step-up rules (this task), evaluated per exercise in this order; the first that fires wins for that exercise:

| Rule | Condition | Result |
|---|---|---|
| Second set | Today is day ≥ 8 counted from the first session; state has 1 set; C has a clean result. First batch (no exercise has 2 sets): the first up to 3 eligible exercises in plan order. Later batch: all eligible, only if today ≥ date of the earliest SECOND_SET in `applied` + 7 days | One `AddSecondSet`, reason "last session clean, next day fine" |
| One more rep | C has a clean result; `target < range.max` | `OneMoreRep(target + 1)`, reason "<target> reps in every set with reserve" |
| Harder variant | 2 sets, `target == range.max`, the last two COMPLETE sessions both have a clean result | `HarderVariant(rung + 1, ladder.getOrNull(rung + 1))`, reason "<max> reps twice with reserve" |
| Longer balance | C.balance has 4 entries, all ≥ `balanceSeconds`, `targetSeconds == balanceSeconds`, `balanceSeconds < 30` | `LongerBalance(+5)`, reason "<n> s held in all four rounds" |

Suppression: drop any suggestion whose `key` is in `declined` with `planWeek(first, declined.date) == planWeek(first, today)`. `DoctorNote` is never suppressed this way.

- [ ] **Step 1: Write the failing tests** (`S` = `Plan.initialState()`; sessions use `clean(state)` unless stated)

| Test | Given | Expected from `suggest` |
|---|---|---|
| `noSessions_noSuggestions` | no sessions | empty |
| `secondSet_notBeforeDay8` | sessions day 1, day 4; today day 7 | no `AddSecondSet` |
| `secondSet_firstBatchOnDay8` | same; today day 8 | `AddSecondSet([CHAIR_SQUAT, WALL_PUSH_UP, ROW])` |
| `secondSet_onlyExercisesWithReserve` | day 4 session: CHAIR_SQUAT reserve BARELY; today day 8 | `AddSecondSet([WALL_PUSH_UP, ROW, GLUTE_BRIDGE])` |
| `secondSet_secondBatchWaitsSevenDays` | first three at 2 sets, applied SECOND_SET on day 8; clean session day 11; today day 14 / day 15 | none / `AddSecondSet([GLUTE_BRIDGE, DEAD_BUG])` |
| `secondSet_winsOverRep` | today day 8, clean | no `OneMoreRep` for the three batch exercises |
| `rep_plusOne` | day 1 clean; today day 4 | `OneMoreRep` for all five, e.g. CHAIR_SQUAT 9, ROW 11, DEAD_BUG 6 |
| `rep_notAboveMax` | CHAIR_SQUAT state target 10, clean | no `OneMoreRep(CHAIR_SQUAT)` |
| `rep_needsEverySet` | CHAIR_SQUAT 2 sets target 8, reps 8, 7 | no `OneMoreRep(CHAIR_SQUAT)` |
| `rep_zeroReps` | CHAIR_SQUAT reps 0 | no step-up for CHAIR_SQUAT, no exception |
| `rep_notRepeatedAfterApply` | session at target 8; state now target 9 | no `OneMoreRep(CHAIR_SQUAT)` |
| `variant_needsTwoSessions` | WALL_PUSH_UP 2 × 10: one clean session / two clean sessions | none / `HarderVariant(WALL_PUSH_UP, 1, "high fixed counter")` |
| `variant_genericAboveLadder` | ROW 2 × 12 clean twice | `HarderVariant(ROW, 1, null)` |
| `variant_skippedSessionIsNeutral` | clean, SKIPPED, clean at 2 × 10 | `HarderVariant` present |
| `variant_lightenedSessionIsNeutral` | clean, LIGHTENED, clean at 2 × 10 | `HarderVariant` present |
| `missingNextDay_blocksStepUps` | latest session `nextDay = null`, clean | no AddSecondSet, OneMoreRep, HarderVariant, LongerBalance, LongerWalk |
| `stoppedExercise_noStepUp` | CHAIR_SQUAT `stopped = true` | nothing for CHAIR_SQUAT |
| `balance_plusFive` | balance target 15, seconds 15, 15, 16, 15 | `LongerBalance(20)` |
| `balance_capAt30` | balance 30, all 30 | no `LongerBalance` |
| `declined_sameWeekSuppressed` | `Declined("rep:CHAIR_SQUAT", day 4)`; today day 5 / day 8 with a new clean session day 7 | absent / present |

- [ ] **Step 2: Run `./gradlew :rules:test --tests '*StepUpTest'`** — Expected: FAIL, `suggest` missing.
- [ ] **Step 3: Implement `suggest` for the rules above.** Step-down rules return nothing yet.
- [ ] **Step 4: Run the tests** — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -am "Add step-up suggestions"`

---

### Task 4: Step-downs, crash block, walks, applying suggestions

**Files:**
- Modify: `rules/.../Suggestions.kt`
- Create: `rules/.../Apply.kt`
- Test: `StepDownTest.kt`, `WalkAndBalanceTest.kt`, `ApplyTest.kt`

**Interfaces:**
- Consumes: Task 3 types
- Produces:

```kotlin
fun easeOne(state: ExerciseState): Easing?       // 2 sets -> BackToOneSet; else target > min -> TargetMinusOne;
                                                 // else rung > 0 -> EasierVariant(rung - 1, ladder name); else null
data class ApplyResult(val state: PlanState, val changes: List<AppliedChange>)
fun applySuggestion(state: PlanState, s: Suggestion, today: LocalDate, basedOnSession: LocalDate?,
                    customLabel: String? = null): ApplyResult
```

Rules added:

| Rule | Condition | Result |
|---|---|---|
| Crash block | `L.nextDay == CRASH` | No step-up of any kind. One `EaseAll`, reason "clear crash after the last session". Per exercise: `Restore(before)` if `applied` holds a SECOND_SET, REP or VARIANT change with `basedOnSession == L.date` for it, else `easeOne(state)`; exercises with no possible easing are left out |
| Doctor note | At least 2 of the last 4 non-skipped sessions have CRASH, and `doctorNoteDismissedOn` is null or before the latest crash session's date | `DoctorNote`, reason = the plan's sentence: "Crashes that repeat or last: get medical advice. Do not try to train through them." |
| Step back, too hard | C has a result at current state, not stopped, with any `reps` entry < `range.min` | `StepBack`, reason "fewer than <min> reps". Easing: `Restore(before)` if the latest `applied` change for this exercise is a VARIANT, else `easeOne` |
| Step back, no reserve | The last two COMPLETE sessions both have a result at current state with reserve BARELY | `StepBack(easeOne)`, reason "reserve was barely there twice" |
| Longer walk | Step-ups allowed; no strength step-up suggestion in the output; no SECOND_SET, REP or VARIANT in `applied` within the current plan week; the two plan weeks before the current one each have ≥ 2 walks with `minutes ≥ state.walkMinutes` | `LongerWalk(walkMinutes + 5)`, reason "two weeks with at least two walks of <n> min" |
| Strength pause after walk step | A WALK change in `applied` within the current plan week | No AddSecondSet, OneMoreRep, HarderVariant |

Step-back is allowed when the next-day answer is missing. Step-back wins over any step-up for the same exercise. LIGHTENED, INCOMPLETE and SKIPPED sessions never trigger a step-back.

`applySuggestion`:

| Suggestion | State change | `AppliedChange` |
|---|---|---|
| AddSecondSet | `sets = 2` for each id | one SECOND_SET per id |
| OneMoreRep | `target = newTarget` | REP |
| HarderVariant | `rung = newRung`, `rungLabel = namedLabel ?: customLabel`, `target = range.min` | VARIANT |
| StepBack / EaseAll | per Easing; `EasierVariant` sets `target = range.min`; `Restore` copies `before` | one EASE per exercise |
| LongerBalance / LongerWalk | new value | BALANCE / WALK, `before = null` |
| DoctorNote | none | none |

- [ ] **Step 1: Write the failing tests**

| Test | Given | Expected |
|---|---|---|
| `crash_blocksAllStepUps` | clean session, `nextDay = CRASH` | only `EaseAll` (no step-up, no walk, no balance) |
| `crash_easeAllOneStepEach` | CHAIR_SQUAT 2 × 8, WALL_PUSH_UP 1 × 8, ROW 1 × 8, DEAD_BUG 1 × 4 rung 1, GLUTE_BRIDGE 1 × 8 rung 0; crash | BackToOneSet; TargetMinusOne(7); (ROW at min, rung 0) absent; EasierVariant(0, "feet on floor"); absent |
| `crash_restoresAcceptedStepUp` | REP applied for CHAIR_SQUAT based on day 4 (before: target 8); day 4 session later set to CRASH | `EaseAll.changes[CHAIR_SQUAT] == Restore(target 8 state)` |
| `crash_blockEndsAfterGoodSession` | crash on day 4, clean session day 8 with AS_USUAL | no `EaseAll`; step-ups present |
| `crash_blockHoldsWhileNextAnswerMissing` | crash on day 4, session day 8 `nextDay = null` | no `EaseAll`, no step-ups |
| `doctorNote_twoOfFour` | sessions: CRASH, AS_USUAL, CRASH | `DoctorNote` present |
| `doctorNote_notAfterDismiss` | same, `doctorNoteDismissedOn` = date of last crash session | absent |
| `doctorNote_skippedNotCounted` | CRASH, then 4 SKIPPED, then CRASH | present |
| `stepBack_belowMin` | CHAIR_SQUAT 1 × 8, reps 5 | `StepBack(CHAIR_SQUAT, TargetMinusOne(7))` |
| `stepBack_newVariantTooHard` | VARIANT applied (before: rung 0, 2 × 10); now rung 1, 2 × 6, reps 5, 4 | `StepBack(WALL_PUSH_UP, Restore(before))` |
| `stepBack_barelyTwice` | reserve BARELY in two COMPLETE sessions / in one | present / absent |
| `stepBack_stoppedExerciseIgnored` | `stopped = true`, reps empty | no `StepBack` |
| `stepBack_lightenedIgnored` | LIGHTENED session, reps below min | no `StepBack` |
| `stepBack_allowedWithoutNextDay` | `nextDay = null`, reps 5 | `StepBack` present |
| `walk_twoWeeksAtTarget` | today day 15; walks day 2, 5 (15 min), day 9, 12 (15, 20 min); last session `nextDay = null` replaced by AS_USUAL; exercise states at max with 1 set and BARELY reserve so no strength step-up fires | `LongerWalk(20)` |
| `walk_shortWalksDoNotCount` | as above, day 12 walk 10 min | absent |
| `walk_notWithStrengthStepUp` | as first, but a clean session makes `OneMoreRep` fire | no `LongerWalk` |
| `walk_notInWeekWithAppliedStrength` | REP applied on day 15 | no `LongerWalk` |
| `strength_pausedAfterWalkStep` | WALK applied on day 15, clean session day 15, today day 16 | no strength step-up |
| `apply_secondSet` | `AddSecondSet([CHAIR_SQUAT, ROW])` | both `sets == 2`; 2 changes of kind SECOND_SET with correct `before` |
| `apply_harderVariantNamed` | WALL_PUSH_UP 2 × 10 → rung 1 | rung 1, label "high fixed counter", target 6, sets 2 |
| `apply_harderVariantCustomLabel` | ROW → rung 1, `customLabel = "red band"` | `rungLabel == "red band"`, target 8 |
| `apply_restore` | `Restore(before)` | state equals `before` |
| `apply_walkAndBalance` | `LongerWalk(20)`, `LongerBalance(20)` | `walkMinutes == 20`, `balanceSeconds == 20` |

- [ ] **Step 2: Run `./gradlew :rules:test`** — Expected: new tests FAIL.
- [ ] **Step 3: Implement the rules in `Suggestions.kt` and `Apply.kt`.**
- [ ] **Step 4: Run `./gradlew :rules:test`** — Expected: all PASS, including Task 3.
- [ ] **Step 5: Commit** — `git add rules && git commit -m "Add step-downs, crash block, walk rule and applying suggestions"`

---

### Task 5: Database, repository, CSV

**Files:**
- Create: `rules/.../HistoryCsv.kt`; test `HistoryCsvTest.kt`
- Create: `app/.../data/Entities.kt`, `Daos.kt`, `AloyDatabase.kt`, `Mappers.kt`, `PlanRepository.kt`
- Modify: `app/build.gradle.kts` (Room, KSP, Robolectric, `testOptions.unitTests.isIncludeAndroidResources = true`), `AloyApp.kt`
- Test: `app/src/test/.../MappersTest.kt`, `RepositoryTest.kt`

**Interfaces:**
- Consumes: all `:rules` types
- Produces:

```kotlin
// rules: HistoryCsv.kt
data class HistoryRow(val date: LocalDate, val status: SessionStatus, val energy: Energy?,
                      val cells: Map<ExerciseId, String>, val balance: String, val nextDay: NextDay?, val note: String)
fun historyCell(reps: List<Int>, label: String, extra: String?): String   // "8 / 8 (at the wall; kitchen counter)"
fun historyCsv(rows: List<HistoryRow>): String                             // RFC 4180, header row, "\n" line ends

// app: PlanRepository.kt
enum class RowType { BAND, DUMBBELL }
data class Settings(val rowType: RowType?, val strengthDays: Set<DayOfWeek>, val reminderOn: Boolean,
                    val reminderMinuteOfDay: Int, val restSeconds: Int, val onboarded: Boolean)
class PlanRepository(db: AloyDatabase, clock: Clock) {
    val settings: Flow<Settings>
    val planState: Flow<PlanState>
    val history: Flow<List<HistoryRow>>
    val walksThisWeek: Flow<List<WalkRecord>>
    suspend fun saveSettings(s: Settings)
    suspend fun setExerciseState(s: ExerciseState)                 // goes through clampState
    suspend fun rulesInput(): RulesInput
    suspend fun accept(s: Suggestion, customLabel: String? = null) // applySuggestion + store state and AppliedChange rows
    suspend fun decline(s: Suggestion)
    suspend fun dismissDoctorNote()
    suspend fun startSession(energy: Energy, choice: LightenChoice): Long     // status INCOMPLETE, date = today at start
    suspend fun skipSession()                                                  // status SKIPPED, energy EXHAUSTED
    suspend fun openSession(): OpenSession?                                    // INCOMPLETE session with date == today
    suspend fun markWarmUpDone(sessionId: Long)
    suspend fun logSet(sessionId: Long, id: ExerciseId, setNumber: Int, reps: Int, extraText: String?)
    suspend fun logReserve(sessionId: Long, id: ExerciseId, reserve: Reserve)
    suspend fun stopExercise(sessionId: Long, id: ExerciseId)
    suspend fun logBalance(sessionId: Long, seconds: Int, support: String)
    suspend fun finishSession(sessionId: Long)                                 // COMPLETE, or LIGHTENED if choice != AS_PLANNED
    suspend fun pendingNextDay(): SessionRef?                                  // latest non-skipped session without answer, nextDayDue == true
    suspend fun saveNextDay(sessionId: Long, answer: NextDay, note: String)
    suspend fun logWalk(date: LocalDate, minutes: Int): Boolean               // false if validateWalk fails
    suspend fun lastSessionStart(): LocalDateTime?
}
data class OpenSession(val id: Long, val planned: List<PlannedExercise>, val logged: List<LoggedExercise>,
                       val warmUpDone: Boolean, val balanceLogged: Int)
data class SessionRef(val id: Long, val date: LocalDate)
```

Tables:

| Table | Columns |
|---|---|
| `sessions` | id, date, startedAt, energy, lightenChoice, status, warmUpDone, nextDay?, nextDayNote, balanceSupport? |
| `exercise_logs` | id, sessionId, exercise, position, rung, rungLabel?, extraText?, plannedSets, target, reserve?, stopped |
| `set_logs` | id, exerciseLogId, setNumber, reps |
| `balance_logs` | id, sessionId, position, seconds, targetSeconds |
| `walks` | id, date, minutes |
| `exercise_states` | exercise (PK), rung, rungLabel?, sets, target |
| `settings` | id = 0, rowType?, strengthDay1, strengthDay2, reminderOn, reminderMinuteOfDay, restSeconds, walkMinutes, balanceSeconds, onboarded, doctorNoteDismissedOn? |
| `applied_changes` | id, date, basedOnSession?, kind, exercise?, beforeRung?, beforeLabel?, beforeSets?, beforeTarget? |
| `declined` | id, key, date |

Defaults on first open: strength days WEDNESDAY and SATURDAY, reminder off, `reminderMinuteOfDay = 600`, `restSeconds = 90`, states from `Plan.initialState()`. `startSession` writes one `exercise_logs` row per planned exercise so a resumed session keeps the targets it started with. A session still INCOMPLETE on a later day stays INCOMPLETE and is not reopened.

- [ ] **Step 1: Write failing tests**

| Test (file) | Given | Expected |
|---|---|---|
| `cell_format` (HistoryCsvTest) | reps 8, 8; "at the wall"; extra "kitchen counter" / null | `"8 / 8 (at the wall; kitchen counter)"` / `"8 / 8 (at the wall)"` |
| `csv_headerAndQuoting` | one row, note `He said "ok", fine` | first line `date,status,energy,chair_squat,wall_push_up,row,glute_bridge,dead_bug,balance,next_day,note`; note field `"He said ""ok"", fine"` |
| `csv_skippedRow` | SKIPPED row, empty cells | exercise fields empty, status `skipped` |
| `mapsSessionToRecord` (MappersTest) | session entity + 2 exercise logs + sets + 4 balance logs | `SessionRecord` with matching reps, reserve, balance seconds |
| `firstOpen_defaults` (RepositoryTest, Robolectric, in-memory Room) | new database | settings and plan state as listed above |
| `sessionRoundTrip` | start GOOD/AS_PLANNED, log everything, finish, save next day AS_USUAL | `rulesInput().sessions.single()` is COMPLETE with the logged reps and AS_USUAL |
| `sessionKeepsStartDate` | clock at 2027-01-06T23:50 for start, 2027-01-07T00:20 for finish | session date 2027-01-06; `pendingNextDay()` returns it on 2027-01-07 |
| `openSession_onlySameDay` | INCOMPLETE session yesterday | `openSession() == null` |
| `lightenedStatus` | start TIRED/ONE_SET, finish | status LIGHTENED, planned sets all 1 |
| `acceptStoresChange` | accept `OneMoreRep(CHAIR_SQUAT, 9)` | state target 9; `rulesInput().applied` has a REP with before target 8 |
| `declineStored` | decline a suggestion | `rulesInput().declined` contains its key with today's date |
| `walkRejected` | `logWalk(today, 0)` | false, nothing stored |
| `setExerciseState_clamped` | target 40 for CHAIR_SQUAT | stored target 10 |

- [ ] **Step 2: Run `./gradlew :rules:test :app:testDebugUnitTest`** — Expected: FAIL.
- [ ] **Step 3: Implement CSV, entities, DAOs, database, mappers, repository.** `AloyApp` builds one database and one repository and exposes them as properties.
- [ ] **Step 4: Run the tests** — Expected: PASS.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "Add database, repository and CSV export"`

---

### Task 6: Content, navigation shell, onboarding, settings

**Files:**
- Create: `app/.../content/PlanContent.kt`, `ui/AppNav.kt`, `ui/onboarding/{OnboardingScreen,OnboardingViewModel}.kt`, `ui/settings/{SettingsScreen,SettingsViewModel}.kt`
- Modify: `MainActivity.kt`

**Interfaces:**
- Consumes: `PlanRepository`
- Produces:

```kotlin
data class ExerciseText(val steps: List<String>, val easier: String, val harderLater: String, val notes: List<String>)
object PlanContent {
    val warmUp: List<String>                                   // the 4 warm-up points
    fun exercise(id: ExerciseId, rowType: RowType): ExerciseText
    val oneLegStand: ExerciseText
    val stopNote: String                                       // pain / dizziness / feeling unwell text
    val planSections: List<Pair<String, List<String>>>         // title to bullet lines, for the Plan tab
}
// AppNav.kt: routes "onboarding", "today", "session", "history", "plan", "settings"
```

- All text in `PlanContent` is copied from `aloy-calisthenics-plan.md` as written. `planSections` holds: Starting point and goal, Load rule, Progression rule, When sleep or energy are poor, Further path, Progress without a max test, Sources (names only).
- Navigation: bottom bar with Today, History, Plan, Settings. `session` and `onboarding` are full-screen without the bar. Start destination is `onboarding` while `settings.onboarded == false`.
- Onboarding: the three questions from the spec's "First start" table. "Start" is enabled once a row type is chosen. The two strength days must differ by at least 2 days in the week cycle; otherwise show "Leave at least 48 hours between the two days." and keep "Start" disabled.
- Settings: row type, strength days (same check), next-day reminder switch and time, rest timer 60–180 s in steps of 15, walk target, and per exercise: variant label, sets, target (saved through `setExerciseState`).

- [ ] **Step 1: Write `PlanContent.kt`.**
- [ ] **Step 2: Implement navigation, onboarding and settings.**
- [ ] **Step 3: Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`** — Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** — `git add -A && git commit -m "Add plan content, navigation, onboarding and settings"`

---

### Task 7: Today screen, suggestions, walks, next-day card

**Files:**
- Create: `app/.../ui/today/{TodayScreen,TodayViewModel}.kt`

**Interfaces:**
- Consumes: `PlanRepository`, `suggest`, `todayKind`, `planWeek`, `isWithin48h`, `estimatedMinutes`
- Produces:

```kotlin
data class TodayUi(val week: Int, val kind: TodayKind, val exercises: List<String>,   // "Chair squat  2 × 8"
                   val minutes: Int, val within48h: Boolean, val canResume: Boolean,
                   val suggestions: List<Suggestion>, val pendingNextDay: SessionRef?, val walkMinutes: Int)
class TodayViewModel(repo: PlanRepository, clock: Clock) { val ui: StateFlow<TodayUi>
    fun accept(s: Suggestion, customLabel: String? = null); fun decline(s: Suggestion)
    fun saveNextDay(id: Long, a: NextDay, note: String); fun logWalk(date: LocalDate, minutes: Int): Boolean }
```

Layout follows the spec's "Today" sketch. Fixed copy:

| Element | Text |
|---|---|
| Header | "Week <n>" (hidden while `week == 0`) |
| Kinds | "Today: strength session · about <n> min" / "A walk, if you like · <n> min" / "Nothing planned today" |
| Buttons | "Start session" / "Continue session" / "Log a walk" |
| 48 h note | "Your last session was less than 48 hours ago. The plan leaves 48 hours between sessions." |
| Suggestion card | title per type, then `reason`, buttons "Accept" and "Not now" |
| Suggestion titles | "Second set for <names>" · "<name>: <n> reps" · "<name>: <label or 'a little harder'>" · "<name>: one step easier" · "Ease every exercise by one step" · "One-leg stand: <n> s" · "One walk 5 min longer" |
| Doctor note | the reason text, button "Understood" |
| Next-day card | "How are you today after training?" · "As usual" / "A bit more tired, within limits" / "Clear crash" · optional note |

- "Start session" is always shown, also on WALK_OFFER and NOTHING days, as a secondary button there.
- Accepting `HarderVariant` with `namedLabel == null` opens a text field "Describe the new step" first.
- Walk sheet: minutes stepper preset to `walkMinutes`, date chips for today and the 6 days before. An invalid entry shows "Enter 1 to 300 minutes."
- The next-day card sits above everything else.

- [ ] **Step 1: Implement view model and screen.**
- [ ] **Step 2: Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`** — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** — `git add -A && git commit -m "Add Today screen with suggestions, walks and next-day card"`

---

### Task 8: Session flow

**Files:**
- Create: `app/.../ui/session/{SessionScreen,SessionViewModel,RestTimer}.kt`

**Interfaces:**
- Consumes: `PlanRepository`, `plannedSession`, `resumePoint`, `restRemaining`, `PlanContent`
- Produces: route `session`; `SessionViewModel(repo, clock)` with `val step: StateFlow<SessionUi>`

Flow:

| Phase | Behaviour |
|---|---|
| Entry | If `openSession()` exists, go to `resumePoint`. Otherwise show the energy check |
| Energy check | "How is your energy today?" · "Good" / "Tired but otherwise fine" / "Very exhausted or ill". If `pendingNextDay()` is not null, ask the next-day question on the same screen above it, with "Skip" |
| Tired | "One set per exercise today" / "Easier variants today" / "As planned" |
| Exhausted | "The plan says: skip today and continue later with the same volume." · "Skip today" (calls `skipSession`, back to Today) / "Train lightly anyway" (ONE_SET) |
| Warm-up | `PlanContent.warmUp` as a list, "Next" |
| Exercise | Spec sketch. Stepper preset to target, range 0–50. Expandable "How to", "Easier", "Harder later". Row: text field "Band / weight"; push-up: "Surface"; preset with the last logged value. Dead bug and dumbbell row show "per side" |
| After a set | Rest timer, unless it was the last set of the exercise; then the reserve question "Still 2–3 clean reps in reserve?" · "Yes" / "Barely" |
| Rest timer | Stores `endsAtMillis`; display from `restRemaining`; "Skip" and "+30 s"; one short vibration at 0, no sound |
| Stop exercise | Shows `PlanContent.stopNote`, "Next exercise" / "End session" |
| One-leg stand | 4 rounds in `resumePoint` order, countdown from `balanceSeconds`, started by tap; "Put foot down" ends early and logs elapsed seconds. Support chips "Hand on wall" / "Fingertips" / "Free" |
| Summary | One line per exercise with logged reps; "Done". No praise, no points |

- `endsAtMillis` lives in `SavedStateHandle`. Every set is written to the database when "Set done" is tapped.
- "End session" before the summary leaves the session INCOMPLETE.

- [ ] **Step 1: Implement view model, timer and screens.**
- [ ] **Step 2: Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`** — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** — `git add -A && git commit -m "Add guided session flow"`

---

### Task 9: History, CSV share, Plan tab

**Files:**
- Create: `app/.../ui/history/{HistoryScreen,HistoryViewModel}.kt`, `ui/plantext/PlanTextScreen.kt`, `app/src/main/res/xml/file_paths.xml`
- Modify: `AndroidManifest.xml` (FileProvider, authority `app.aloyplan.files`)

**Interfaces:**
- Consumes: `repo.history`, `repo.walksThisWeek`, `historyCsv`, `PlanContent.planSections`

- History: newest first, one card per session with date, the five cells, balance, next-day answer and note. Skipped sessions read "Skipped (exhausted)" in normal text colour. Tapping the next-day line of the latest session opens the same answer dialog for editing.
- Below: "Walks this week" with dates and minutes. No target comparison, no totals against a goal.
- "Share as CSV": writes `cacheDir/history/aloy-plan-history.csv`, shares with `ACTION_SEND`, type `text/csv`.
- Plan tab: `planSections` as headed bullet lists.

- [ ] **Step 1: Implement.**
- [ ] **Step 2: Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`** — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** — `git add -A && git commit -m "Add history, CSV share and plan text"`

---

### Task 10: Next-day reminder

**Files:**
- Create: `app/.../reminder/NextDayReminder.kt`
- Modify: `AndroidManifest.xml` (`POST_NOTIFICATIONS`), `PlanRepository.kt`, `SettingsScreen.kt`, `app/build.gradle.kts` (WorkManager)
- Test: `app/src/test/.../ReminderDelayTest.kt`

**Interfaces:**
- Produces:

```kotlin
fun reminderDelayMillis(now: LocalDateTime, sessionDate: LocalDate, minuteOfDay: Int): Long   // to sessionDate + 1 at that time, never below 0
object NextDayReminder { fun schedule(context: Context, sessionDate: LocalDate, minuteOfDay: Int); fun cancel(context: Context) }
```

- Unique work name `next-day`, policy REPLACE. The worker posts nothing if `pendingNextDay()` is null.
- Channel `next_day`, importance LOW, no sound, no vibration. Title "Aloy Plan", text "How are you today after training?". Tap opens `MainActivity`.
- Scheduled in `finishSession` when `reminderOn`. Cancelled in `saveNextDay` and when the switch is turned off.
- Turning the switch on requests `POST_NOTIFICATIONS` on API 33+. If denied, the switch goes back to off and the line "Notifications are off for this app. The question still appears on Today." is shown.

- [ ] **Step 1: Write failing tests**

| Test | Given | Expected |
|---|---|---|
| `delay_nextMorning` | now 2027-01-06T19:00, session 2027-01-06, minute 600 | 15 h in ms |
| `delay_neverNegative` | now 2027-01-08T12:00, session 2027-01-06 | 0 |

- [ ] **Step 2: Run `./gradlew :app:testDebugUnitTest`** — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`** — Expected: PASS.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "Add optional next-day reminder"`

---

### Task 11: Smoke tests, permission check, README

**Files:**
- Create: `app/src/test/.../SmokeTest.kt`, `README.md`

- [ ] **Step 1: Write Robolectric Compose smoke tests**

| Test | Steps | Expected |
|---|---|---|
| `firstStart_showsOnboarding` | launch `MainActivity` on a fresh database | node with text "Start" exists and is disabled |
| `onboarding_toToday` | choose "Band", tap "Start" | "Start session" is displayed |
| `fullSession_oneSetEach` | from Today: start, "Good", warm-up "Next", for each exercise "Set done" then "Yes", four balance rounds ended with "Put foot down", "Done" | Today is shown again; History shows one session with "8" in the chair squat cell |
| `skip_leavesNoWarning` | start, "Very exhausted or ill", "Skip today" | History shows "Skipped (exhausted)"; no node contains "missed" |

- [ ] **Step 2: Run `./gradlew :app:testDebugUnitTest --tests '*SmokeTest'`** — Expected: PASS. Fix app code if a test exposes a crash.

- [ ] **Step 3: Check permissions of the APK**

Run: `./gradlew :app:assembleDebug && /opt/android-sdk/build-tools/36.0.0/aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk`
Expected: no line contains `android.permission.INTERNET`.

- [ ] **Step 4: Run lint and the full suite**

Run: `./gradlew :rules:test :app:testDebugUnitTest :app:lintDebug`
Expected: BUILD SUCCESSFUL, no lint errors.

- [ ] **Step 5: Write `README.md`**

Sections: what the app is (3 bullets), build command, where the APK is, how I install it (copy the APK to the phone, allow install from this source, open it), what was not tested (real device, notification delivery, vibration, look of the screens).

- [ ] **Step 6: Commit** — `git add -A && git commit -m "Add smoke tests and README"`

---

## Spec coverage

| Spec section | Task |
|---|---|
| Decisions, constraints | 1, Global Constraints |
| First start | 6 |
| Today | 7 |
| Energy check, Session | 8 |
| Next day | 7, 8 (missing answer), 10 |
| Walk | 7 |
| History, CSV | 5, 9 |
| Plan | 6, 9 |
| Rules: state, suggestions, edge cases, ladders | 2, 3, 4 |
| Data | 5 |
| Must never happen | Global Constraints, 7, 9, 11 (`skip_leavesNoWarning`) |
| Done when | 11; install and one real session stay with me |
