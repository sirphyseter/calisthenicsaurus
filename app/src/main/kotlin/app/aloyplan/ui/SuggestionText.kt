package app.aloyplan.ui

import app.aloyplan.rules.ExerciseId
import app.aloyplan.rules.Plan
import app.aloyplan.rules.Suggestion

fun exerciseName(id: ExerciseId): String = Plan.spec(id).name

/** The headline of a suggestion card. The reason is shown below it. */
fun suggestionTitle(s: Suggestion): String = when (s) {
    is Suggestion.AddSecondSet -> "Second set for " + s.ids.joinToString(", ") { exerciseName(it).lowercase() }
    is Suggestion.OneMoreRep -> "${exerciseName(s.id)}: ${s.newTarget} reps"
    is Suggestion.HarderVariant -> "${exerciseName(s.id)}: ${s.namedLabel ?: "a little harder"}"
    is Suggestion.StepBack -> "${exerciseName(s.id)}: one step easier"
    is Suggestion.EaseAll -> "Ease every exercise by one step"
    is Suggestion.LongerBalance -> "One-leg stand: ${s.newSeconds} s"
    is Suggestion.LongerWalk -> "One walk 5 min longer"
    is Suggestion.DoctorNote -> "A note from the plan"
}
