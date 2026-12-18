package app.aloyplan.rules

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** [EASE] is one exercise stepped back; [EASE_ALL] is everything eased after a crash. */
enum class ChangeKind { SECOND_SET, REP, VARIANT, WALK, BALANCE, EASE, EASE_ALL }

/** A change I accepted. [before] is the exercise state it replaced; null for walk and balance changes. */
data class AppliedChange(
    val date: LocalDate,
    val basedOnSession: LocalDate?,
    val kind: ChangeKind,
    val before: ExerciseState?,
)

data class Declined(val key: String, val date: LocalDate)

sealed interface Easing {
    data object BackToOneSet : Easing
    data class TargetMinusOne(val newTarget: Int) : Easing
    data class EasierVariant(val newRung: Int, val namedLabel: String?) : Easing
    data class Restore(val before: ExerciseState) : Easing
}

sealed interface Suggestion {
    val key: String
    val reason: String

    data class AddSecondSet(val ids: List<ExerciseId>, override val reason: String) : Suggestion {
        override val key get() = "second-set"
    }

    data class OneMoreRep(val id: ExerciseId, val newTarget: Int, override val reason: String) : Suggestion {
        override val key get() = "rep:$id"
    }

    data class HarderVariant(
        val id: ExerciseId,
        val newRung: Int,
        val namedLabel: String?,
        override val reason: String,
    ) : Suggestion {
        override val key get() = "variant:$id"
    }

    data class StepBack(val id: ExerciseId, val easing: Easing, override val reason: String) : Suggestion {
        override val key get() = "back:$id"
    }

    data class EaseAll(val changes: Map<ExerciseId, Easing>, override val reason: String) : Suggestion {
        override val key get() = "ease-all"
    }

    data class LongerBalance(val newSeconds: Int, override val reason: String) : Suggestion {
        override val key get() = "balance"
    }

    data class LongerWalk(val newMinutes: Int, override val reason: String) : Suggestion {
        override val key get() = "walk"
    }

    data class DoctorNote(override val reason: String) : Suggestion {
        override val key get() = "doctor"
    }
}

/** [sessions] in ascending date order. */
data class RulesInput(
    val today: LocalDate,
    val sessions: List<SessionRecord>,
    val state: PlanState,
    val walks: List<WalkRecord>,
    val applied: List<AppliedChange>,
    val declined: List<Declined>,
    val doctorNoteDismissedOn: LocalDate?,
)

private fun NextDay?.allowsStepUp(): Boolean = this != null && this != NextDay.CRASH

/** The result of [state]'s exercise in this session, if it was done at exactly the current state and not stopped. */
private fun SessionRecord.resultAt(state: ExerciseState): ExerciseResult? =
    results.firstOrNull {
        it.id == state.id && !it.stopped && it.rung == state.rung && it.sets == state.sets && it.target == state.target
    }

private fun ExerciseResult.isClean(): Boolean =
    reps.size == sets && reps.all { it >= target } && reserve == Reserve.YES

private val STRENGTH_KINDS = setOf(ChangeKind.SECOND_SET, ChangeKind.REP, ChangeKind.VARIANT)

const val DOCTOR_NOTE = "Crashes that repeat or last: get medical advice. Do not try to train through them."

private fun Suggestion.isStrengthStepUp(): Boolean =
    this is Suggestion.AddSecondSet || this is Suggestion.OneMoreRep || this is Suggestion.HarderVariant

/** One step easier for one exercise, or null when the plan has nothing easier to offer. */
fun easeOne(state: ExerciseState): Easing? {
    val spec = Plan.spec(state.id)
    return when {
        state.sets >= 2 -> Easing.BackToOneSet
        state.target > spec.range.min -> Easing.TargetMinusOne(state.target - 1)
        state.rung > 0 -> Easing.EasierVariant(state.rung - 1, spec.ladder.getOrNull(state.rung - 1))
        else -> null
    }
}

/**
 * Everything the app may suggest before the next session. Nothing here changes any state;
 * see [applySuggestion] for that.
 *
 * Sessions I skipped are ignored throughout. After a clear crash the only strength suggestion is to ease.
 */
fun suggest(input: RulesInput): List<Suggestion> {
    val live = input.sessions.filter { it.status != SessionStatus.SKIPPED }.sortedBy { it.date }
    val first = live.firstOrNull() ?: return emptyList()
    val last = live.last()
    val complete = live.filter { it.status == SessionStatus.COMPLETE }
    val latestComplete = complete.lastOrNull()
    val today = input.today
    val week = planWeek(first.date, today)
    val state = input.state
    val out = mutableListOf<Suggestion>()

    fun declined(s: Suggestion) = input.declined.any { it.key == s.key && planWeek(first.date, it.date) == week }
    fun appliedThisWeek(kinds: Set<ChangeKind>) =
        input.applied.any { it.kind in kinds && planWeek(first.date, it.date) == week }

    doctorNote(live, input.doctorNoteDismissedOn)?.let { out += it }

    if (last.nextDay == NextDay.CRASH) {
        easeAll(state, last, input.applied)?.takeUnless(::declined)?.let { out += it }
        return out
    }

    if (latestComplete != null) {
        out += stepBacks(state, complete, latestComplete, input.applied).filterNot(::declined)
    }

    val stepUpsAllowed = last.nextDay.allowsStepUp() && latestComplete?.nextDay.allowsStepUp()
    if (stepUpsAllowed && latestComplete != null) {
        // A session I lightened or did not finish since then says more about today than the clean one before it.
        if (last === latestComplete) {
            if (!appliedThisWeek(setOf(ChangeKind.WALK))) {
                val secondSetThisWeek = input.applied
                    .filter { it.kind == ChangeKind.SECOND_SET && planWeek(first.date, it.date) == week }
                    .mapNotNull { it.before?.id }
                    .toSet()
                out += strengthStepUps(
                    state, complete, latestComplete, first.date, today, input.applied, secondSetThisWeek,
                ).filterNot(::declined)
            }
            longerBalance(state, latestComplete)?.takeUnless(::declined)?.let { out += it }
        }
        val walkFree = !appliedThisWeek(STRENGTH_KINDS) && !appliedThisWeek(setOf(ChangeKind.WALK))
        if (out.none { it.isStrengthStepUp() } && walkFree) {
            longerWalk(state, input.walks, first.date, week)?.takeUnless(::declined)?.let { out += it }
        }
    }
    return out
}

private fun doctorNote(live: List<SessionRecord>, dismissedOn: LocalDate?): Suggestion.DoctorNote? {
    val crashes = live.takeLast(4).filter { it.nextDay == NextDay.CRASH }
    if (crashes.size < 2) return null
    val latestCrash = crashes.last().date
    if (dismissedOn != null && !dismissedOn.isBefore(latestCrash)) return null
    return Suggestion.DoctorNote(DOCTOR_NOTE)
}

private fun easeAll(state: PlanState, crashed: SessionRecord, applied: List<AppliedChange>): Suggestion.EaseAll? {
    val alreadyEased = applied.any { it.kind == ChangeKind.EASE_ALL && it.basedOnSession == crashed.date }
    if (alreadyEased) return null
    val changes = LinkedHashMap<ExerciseId, Easing>()
    for (spec in Plan.exercises) {
        val s = state.exercises.getValue(spec.id)
        val stepUp = applied.firstOrNull {
            it.kind in STRENGTH_KINDS && it.basedOnSession == crashed.date && it.before?.id == spec.id
        }
        val easing = stepUp?.before?.let { Easing.Restore(it) } ?: easeOne(s)
        if (easing != null) changes[spec.id] = easing
    }
    return if (changes.isEmpty()) null else Suggestion.EaseAll(changes, "clear crash after the last session")
}

private fun stepBacks(
    state: PlanState,
    complete: List<SessionRecord>,
    latest: SessionRecord,
    applied: List<AppliedChange>,
): List<Suggestion.StepBack> {
    val out = mutableListOf<Suggestion.StepBack>()
    for (spec in Plan.exercises) {
        val s = state.exercises.getValue(spec.id)
        val result = latest.resultAt(s) ?: continue
        if (result.reps.any { it < spec.range.min }) {
            val lastChange = applied.filter { it.before?.id == spec.id }.maxByOrNull { it.date }
            val easing = if (lastChange?.kind == ChangeKind.VARIANT) Easing.Restore(lastChange.before!!) else easeOne(s)
            if (easing != null) out += Suggestion.StepBack(spec.id, easing, "fewer than ${spec.range.min} reps")
            continue
        }
        val lastTwo = complete.takeLast(2)
        if (lastTwo.size == 2 && lastTwo.all { it.resultAt(s)?.reserve == Reserve.BARELY }) {
            easeOne(s)?.let { out += Suggestion.StepBack(spec.id, it, "reserve was barely there twice") }
        }
    }
    return out
}

private fun longerWalk(state: PlanState, walks: List<WalkRecord>, firstDate: LocalDate, week: Int): Suggestion.LongerWalk? {
    if (week < 3) return null
    val target = state.walkMinutes
    val enough = (week - 2 until week).all { w ->
        walks.count { planWeek(firstDate, it.date) == w && it.minutes >= target } >= 2
    }
    if (!enough) return null
    return Suggestion.LongerWalk(target + Plan.WALK_STEP, "two weeks with at least two walks of $target min")
}

private fun strengthStepUps(
    state: PlanState,
    complete: List<SessionRecord>,
    latest: SessionRecord,
    firstDate: LocalDate,
    today: LocalDate,
    applied: List<AppliedChange>,
    secondSetThisWeek: Set<ExerciseId>,
): List<Suggestion> {
    val out = mutableListOf<Suggestion>()
    val states = Plan.exercises.map { state.exercises.getValue(it.id) }

    val secondSetIds = secondSetBatch(states, latest, firstDate, today, applied)
    if (secondSetIds.isNotEmpty()) {
        out += Suggestion.AddSecondSet(secondSetIds, "last session clean, next day fine")
    }

    for (s in states) {
        if (s.id in secondSetIds || s.id in secondSetThisWeek) continue
        val range = Plan.spec(s.id).range
        val result = latest.resultAt(s) ?: continue
        if (!result.isClean()) continue
        if (s.target < range.max) {
            out += Suggestion.OneMoreRep(s.id, s.target + 1, "${s.target} reps in every set with reserve")
        } else if (s.sets == 2) {
            val lastTwo = complete.takeLast(2)
            if (lastTwo.size == 2 && lastTwo.all { it.resultAt(s)?.isClean() == true }) {
                val rung = s.rung + 1
                out += Suggestion.HarderVariant(
                    s.id, rung, Plan.spec(s.id).ladder.getOrNull(rung), "${range.max} reps twice with reserve",
                )
            }
        }
    }
    return out
}

private fun secondSetBatch(
    states: List<ExerciseState>,
    latest: SessionRecord,
    firstDate: LocalDate,
    today: LocalDate,
    applied: List<AppliedChange>,
): List<ExerciseId> {
    val dayNumber = ChronoUnit.DAYS.between(firstDate, today) + 1
    if (dayNumber < Plan.SECOND_SET_FROM_DAY) return emptyList()
    val eligible = states.filter { it.sets == 1 && latest.resultAt(it)?.isClean() == true }.map { it.id }
    if (states.none { it.sets == 2 }) return eligible.take(Plan.FIRST_BATCH_SIZE)
    val firstBatchDate = applied.filter { it.kind == ChangeKind.SECOND_SET }.minOfOrNull { it.date }
    val gapOver = firstBatchDate == null ||
        !today.isBefore(firstBatchDate.plusDays(Plan.SECOND_BATCH_GAP_DAYS.toLong()))
    return if (gapOver) eligible else emptyList()
}

private fun longerBalance(state: PlanState, latest: SessionRecord): Suggestion.LongerBalance? {
    val b = latest.balance ?: return null
    val target = state.balanceSeconds
    if (b.targetSeconds != target || target >= Plan.BALANCE_MAX) return null
    if (b.seconds.size != BALANCE_ROUNDS || b.seconds.any { it < target }) return null
    return Suggestion.LongerBalance(
        (target + Plan.BALANCE_STEP).coerceAtMost(Plan.BALANCE_MAX), "$target s held in all four rounds",
    )
}
