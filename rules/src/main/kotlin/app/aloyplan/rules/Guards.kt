package app.aloyplan.rules

import java.time.LocalDate

/** Brings a hand-edited state back inside what the plan allows. */
fun clampState(state: ExerciseState): ExerciseState {
    val range = Plan.spec(state.id).range
    return state.copy(
        rung = state.rung.coerceAtLeast(0),
        sets = state.sets.coerceIn(1, 2),
        target = state.target.coerceIn(range.min, range.max),
    )
}

fun validateWalk(date: LocalDate, minutes: Int, today: LocalDate): Boolean =
    minutes in 1..300 && !date.isAfter(today)

/** Exactly two strength days, at least two days apart around the week, so 48 hours always lie between sessions. */
fun strengthDaysValid(days: Set<java.time.DayOfWeek>): Boolean {
    if (days.size != 2) return false
    val (a, b) = days.map { it.value }.sorted()
    val gap = b - a
    return minOf(gap, 7 - gap) >= 2
}
