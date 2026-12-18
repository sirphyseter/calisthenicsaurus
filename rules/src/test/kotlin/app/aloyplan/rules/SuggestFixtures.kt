package app.aloyplan.rules

import java.time.LocalDate
import kotlin.test.assertTrue

val S: PlanState = Plan.initialState()

fun input(
    today: LocalDate,
    sessions: List<SessionRecord>,
    state: PlanState = S,
    walks: List<WalkRecord> = emptyList(),
    applied: List<AppliedChange> = emptyList(),
    declined: List<Declined> = emptyList(),
    doctorNoteDismissedOn: LocalDate? = null,
) = RulesInput(today, sessions, state, walks, applied, declined, doctorNoteDismissedOn)

inline fun <reified T : Suggestion> List<Suggestion>.of(): List<T> = filterIsInstance<T>()

fun List<Suggestion>.isStrengthStepUp(): Boolean =
    any { it is Suggestion.AddSecondSet || it is Suggestion.OneMoreRep || it is Suggestion.HarderVariant }

fun List<Suggestion>.assertNoStepUp() {
    assertTrue(none {
        it is Suggestion.AddSecondSet || it is Suggestion.OneMoreRep || it is Suggestion.HarderVariant ||
            it is Suggestion.LongerBalance || it is Suggestion.LongerWalk
    }, "unexpected step-up in $this")
}

fun List<Suggestion>.touching(id: ExerciseId): List<Suggestion> = filter {
    when (it) {
        is Suggestion.AddSecondSet -> id in it.ids
        is Suggestion.OneMoreRep -> it.id == id
        is Suggestion.HarderVariant -> it.id == id
        is Suggestion.StepBack -> it.id == id
        is Suggestion.EaseAll -> id in it.changes
        else -> false
    }
}
