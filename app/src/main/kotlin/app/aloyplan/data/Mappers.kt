package app.aloyplan.data

import app.aloyplan.rules.AppliedChange
import app.aloyplan.rules.BalanceResult
import app.aloyplan.rules.ExerciseResult
import app.aloyplan.rules.ExerciseState
import app.aloyplan.rules.HistoryRow
import app.aloyplan.rules.LoggedExercise
import app.aloyplan.rules.Plan
import app.aloyplan.rules.PlanState
import app.aloyplan.rules.PlannedExercise
import app.aloyplan.rules.SessionRecord
import app.aloyplan.rules.historyCell

private fun SessionFull.ordered(): List<ExerciseLogFull> = exercises.sortedBy { it.log.position }
private fun ExerciseLogFull.reps(): List<Int> = sets.sortedBy { it.setNumber }.map { it.reps }
private fun SessionFull.balanceSeconds(): List<Int> = balance.sortedBy { it.position }.map { it.seconds }

fun SessionFull.toRecord(): SessionRecord = SessionRecord(
    date = session.date,
    status = session.status,
    results = ordered().map {
        ExerciseResult(
            it.log.exercise, it.log.rung, it.log.plannedSets, it.log.target, it.reps(), it.log.reserve, it.log.stopped,
        )
    },
    balance = balance.minByOrNull { it.position }?.let { BalanceResult(it.targetSeconds, balanceSeconds()) },
    nextDay = session.nextDay,
)

fun SessionFull.toHistoryRow(): HistoryRow = HistoryRow(
    date = session.date,
    status = session.status,
    energy = session.energy,
    cells = ordered().associate { e ->
        val reps = e.reps()
        val label = Plan.label(e.log.exercise, e.log.rung, e.log.rungLabel)
        val cell = when {
            reps.isEmpty() && e.log.stopped -> "stopped"
            reps.isEmpty() -> ""
            e.log.stopped -> historyCell(reps, label, e.log.extraText) + ", stopped"
            else -> historyCell(reps, label, e.log.extraText)
        }
        e.log.exercise to cell
    },
    balance = if (balance.isEmpty()) "" else
        balanceSeconds().joinToString(", ") + " s" + (session.balanceSupport?.let { " ($it)" } ?: ""),
    nextDay = session.nextDay,
    note = session.nextDayNote,
)

fun SessionFull.toOpenSession(): OpenSession = OpenSession(
    id = session.id,
    status = session.status,
    planned = ordered().map {
        PlannedExercise(it.log.exercise, it.log.rung, it.log.rungLabel, it.log.plannedSets, it.log.target)
    },
    logged = ordered().map { LoggedExercise(it.log.exercise, it.reps(), it.log.reserve, it.log.stopped) },
    warmUpDone = session.warmUpDone,
    balanceLogged = balance.size,
)

fun ExerciseStateEntity.toState() = ExerciseState(exercise, rung, rungLabel, sets, target)
fun ExerciseState.toEntity() = ExerciseStateEntity(id, rung, rungLabel, sets, target)

fun planStateOf(states: List<ExerciseStateEntity>, settings: SettingsEntity): PlanState {
    val initial = Plan.initialState()
    return PlanState(
        initial.exercises + states.associate { it.exercise to it.toState() },
        settings.balanceSeconds,
        settings.walkMinutes,
    )
}

fun SettingsEntity.toSettings() = Settings(
    rowType, setOf(strengthDay1, strengthDay2), reminderOn, reminderMinuteOfDay, restSeconds, onboarded,
)

fun AppliedChangeEntity.toChange() = AppliedChange(
    date, basedOnSession, kind,
    exercise?.let { ExerciseState(it, beforeRung ?: 0, beforeLabel, beforeSets ?: 1, beforeTarget ?: 0) },
)

fun AppliedChange.toEntity() = AppliedChangeEntity(
    date = date, basedOnSession = basedOnSession, kind = kind, exercise = before?.id,
    beforeRung = before?.rung, beforeLabel = before?.rungLabel, beforeSets = before?.sets, beforeTarget = before?.target,
)
