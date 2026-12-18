package app.aloyplan.rules

data class PlannedExercise(val id: ExerciseId, val rung: Int, val rungLabel: String?, val sets: Int, val target: Int)

enum class LightenChoice { AS_PLANNED, ONE_SET, EASIER_VARIANT }

fun plannedSession(state: PlanState, choice: LightenChoice): List<PlannedExercise> =
    Plan.exercises.map { spec ->
        val s = state.exercises.getValue(spec.id)
        when (choice) {
            LightenChoice.AS_PLANNED -> PlannedExercise(s.id, s.rung, s.rungLabel, s.sets, s.target)
            LightenChoice.ONE_SET -> PlannedExercise(s.id, s.rung, s.rungLabel, 1, s.target)
            LightenChoice.EASIER_VARIANT ->
                if (s.rung > 0) PlannedExercise(s.id, s.rung - 1, null, s.sets, s.target)
                else PlannedExercise(s.id, s.rung, s.rungLabel, s.sets, s.target)
        }
    }

data class LoggedExercise(val id: ExerciseId, val reps: List<Int>, val reserve: Reserve?, val stopped: Boolean)

sealed interface SessionStep {
    data object WarmUp : SessionStep

    /** [index] is 0-based into the planned list, [setNumber] is 1-based. */
    data class ExerciseSet(val index: Int, val setNumber: Int) : SessionStep
    data class ReserveQuestion(val index: Int) : SessionStep

    /** [round] is 1 or 2. Order: left, right, left, right. */
    data class Balance(val round: Int, val leftSide: Boolean) : SessionStep
    data object Summary : SessionStep
}

const val BALANCE_ROUNDS = 4

/** Where a session continues, derived only from what is already stored. */
fun resumePoint(
    planned: List<PlannedExercise>,
    logged: List<LoggedExercise>,
    warmUpDone: Boolean,
    balanceLogged: Int,
): SessionStep {
    if (!warmUpDone) return SessionStep.WarmUp
    val byId = logged.associateBy { it.id }
    planned.forEachIndexed { index, p ->
        val log = byId[p.id]
        if (log?.stopped == true) return@forEachIndexed
        val done = log?.reps?.size ?: 0
        if (done < p.sets) return SessionStep.ExerciseSet(index, done + 1)
        if (log?.reserve == null) return SessionStep.ReserveQuestion(index)
    }
    if (balanceLogged < BALANCE_ROUNDS) {
        return SessionStep.Balance(round = balanceLogged / 2 + 1, leftSide = balanceLogged % 2 == 0)
    }
    return SessionStep.Summary
}

fun restRemaining(endsAtMillis: Long, nowMillis: Long): Int =
    ((endsAtMillis - nowMillis).coerceAtLeast(0) / 1000).toInt()
