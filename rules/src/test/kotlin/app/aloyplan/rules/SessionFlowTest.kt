package app.aloyplan.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionFlowTest {
    private val initial = Plan.initialState()
    private fun planned(state: PlanState = initial) = plannedSession(state, LightenChoice.AS_PLANNED)
    private fun done(p: PlannedExercise) = LoggedExercise(p.id, List(p.sets) { p.target }, Reserve.YES, false)

    @Test
    fun planned_oneSet() {
        val state = initial.with(st(ExerciseId.CHAIR_SQUAT, sets = 2), st(ExerciseId.ROW, sets = 2))
        val p = plannedSession(state, LightenChoice.ONE_SET)
        assertTrue(p.all { it.sets == 1 })
        assertEquals(listOf(8, 8, 10, 10, 5), p.map { it.target })
    }

    @Test
    fun planned_easierVariant() {
        val p = plannedSession(initial, LightenChoice.EASIER_VARIANT)
        assertEquals(0, p.first { it.id == ExerciseId.DEAD_BUG }.rung)
        assertEquals(0, p.first { it.id == ExerciseId.CHAIR_SQUAT }.rung)
    }

    @Test
    fun resume_start() {
        assertEquals(SessionStep.WarmUp, resumePoint(planned(), emptyList(), warmUpDone = false, balanceLogged = 0))
    }

    @Test
    fun resume_midExercise() {
        val p = planned(initial.with(st(ExerciseId.CHAIR_SQUAT, sets = 2)))
        val logged = listOf(LoggedExercise(ExerciseId.CHAIR_SQUAT, listOf(8), null, false))
        assertEquals(SessionStep.ExerciseSet(0, 2), resumePoint(p, logged, true, 0))
    }

    @Test
    fun resume_reserveQuestion() {
        val logged = listOf(LoggedExercise(ExerciseId.CHAIR_SQUAT, listOf(8), null, false))
        assertEquals(SessionStep.ReserveQuestion(0), resumePoint(planned(), logged, true, 0))
    }

    @Test
    fun resume_skipsStopped() {
        val logged = listOf(LoggedExercise(ExerciseId.CHAIR_SQUAT, emptyList(), null, true))
        assertEquals(SessionStep.ExerciseSet(1, 1), resumePoint(planned(), logged, true, 0))
    }

    @Test
    fun resume_balance() {
        val p = planned()
        assertEquals(SessionStep.Balance(1, leftSide = false), resumePoint(p, p.map(::done), true, 1))
    }

    @Test
    fun resume_summary() {
        val p = planned()
        assertEquals(SessionStep.Summary, resumePoint(p, p.map(::done), true, 4))
    }

    @Test
    fun restRemaining_neverNegative() {
        assertEquals(60, restRemaining(90_000, 30_000))
        assertEquals(0, restRemaining(90_000, 95_000))
    }
}
