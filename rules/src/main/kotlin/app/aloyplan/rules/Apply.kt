package app.aloyplan.rules

import java.time.LocalDate

data class ApplyResult(val state: PlanState, val changes: List<AppliedChange>)

/**
 * The new plan state after I accept [s], plus one record per changed exercise so the change can be taken back.
 * [customLabel] names a harder step the plan has no name for.
 */
fun applySuggestion(
    state: PlanState,
    s: Suggestion,
    today: LocalDate,
    basedOnSession: LocalDate?,
    customLabel: String? = null,
): ApplyResult {
    val exercises = state.exercises.toMutableMap()
    val changes = mutableListOf<AppliedChange>()

    fun change(id: ExerciseId, kind: ChangeKind, update: (ExerciseState) -> ExerciseState) {
        val before = exercises.getValue(id)
        exercises[id] = update(before)
        changes += AppliedChange(today, basedOnSession, kind, before)
    }

    fun ease(id: ExerciseId, easing: Easing, kind: ChangeKind) = change(id, kind) { before ->
        when (easing) {
            Easing.BackToOneSet -> before.copy(sets = 1)
            is Easing.TargetMinusOne -> before.copy(target = easing.newTarget)
            is Easing.EasierVariant ->
                before.copy(rung = easing.newRung, rungLabel = easing.namedLabel, target = Plan.spec(id).range.min)
            is Easing.Restore -> easing.before
        }
    }

    when (s) {
        is Suggestion.AddSecondSet -> s.ids.forEach { id -> change(id, ChangeKind.SECOND_SET) { it.copy(sets = 2) } }
        is Suggestion.OneMoreRep -> change(s.id, ChangeKind.REP) { it.copy(target = s.newTarget) }
        is Suggestion.HarderVariant -> change(s.id, ChangeKind.VARIANT) {
            it.copy(rung = s.newRung, rungLabel = s.namedLabel ?: customLabel, target = Plan.spec(s.id).range.min)
        }
        is Suggestion.StepBack -> ease(s.id, s.easing, ChangeKind.EASE)
        is Suggestion.EaseAll -> s.changes.forEach { (id, easing) -> ease(id, easing, ChangeKind.EASE_ALL) }
        is Suggestion.LongerBalance -> {
            changes += AppliedChange(today, basedOnSession, ChangeKind.BALANCE, null)
            return ApplyResult(state.copy(balanceSeconds = s.newSeconds), changes)
        }
        is Suggestion.LongerWalk -> {
            changes += AppliedChange(today, basedOnSession, ChangeKind.WALK, null)
            return ApplyResult(state.copy(walkMinutes = s.newMinutes), changes)
        }
        is Suggestion.DoctorNote -> Unit
    }
    return ApplyResult(state.copy(exercises = exercises), changes)
}
