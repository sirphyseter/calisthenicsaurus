package app.aloyplan.rules

import java.time.LocalDate

/** A Wednesday. Day 1 of the plan in every test. */
val D0: LocalDate = LocalDate.of(2027, 1, 6)

fun day(n: Int): LocalDate = D0.plusDays(n.toLong() - 1)

fun st(
    id: ExerciseId,
    rung: Int = Plan.spec(id).startRung,
    sets: Int = 1,
    target: Int = Plan.spec(id).startTarget,
) = ExerciseState(id, rung, null, sets, target)

fun res(s: ExerciseState, vararg reps: Int, reserve: Reserve? = Reserve.YES, stopped: Boolean = false) =
    ExerciseResult(s.id, s.rung, s.sets, s.target, reps.toList(), reserve, stopped)

/** Every exercise: all sets at target, reserve YES. */
fun clean(state: PlanState): List<ExerciseResult> =
    Plan.exercises.map { spec ->
        val s = state.exercises.getValue(spec.id)
        ExerciseResult(s.id, s.rung, s.sets, s.target, List(s.sets) { s.target }, Reserve.YES, false)
    }

fun session(
    date: LocalDate,
    results: List<ExerciseResult>,
    status: SessionStatus = SessionStatus.COMPLETE,
    nextDay: NextDay? = NextDay.AS_USUAL,
    balance: BalanceResult? = null,
) = SessionRecord(date, status, results, balance, nextDay)

fun PlanState.with(vararg states: ExerciseState): PlanState =
    copy(exercises = exercises + states.associateBy { it.id })

fun List<ExerciseResult>.with(vararg results: ExerciseResult): List<ExerciseResult> {
    val byId = results.associateBy { it.id }
    return map { byId[it.id] ?: it }
}
