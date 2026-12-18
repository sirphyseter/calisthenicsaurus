package app.aloyplan.rules

import app.aloyplan.rules.ExerciseId.CHAIR_SQUAT
import app.aloyplan.rules.ExerciseId.DEAD_BUG
import app.aloyplan.rules.ExerciseId.ROW
import app.aloyplan.rules.ExerciseId.WALL_PUSH_UP
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApplyTest {
    @Test
    fun apply_secondSet() {
        val r = applySuggestion(S, Suggestion.AddSecondSet(listOf(CHAIR_SQUAT, ROW), "r"), day(8), day(4))
        assertEquals(2, r.state.exercises.getValue(CHAIR_SQUAT).sets)
        assertEquals(2, r.state.exercises.getValue(ROW).sets)
        assertEquals(1, r.state.exercises.getValue(WALL_PUSH_UP).sets)
        assertEquals(
            listOf(
                AppliedChange(day(8), day(4), ChangeKind.SECOND_SET, st(CHAIR_SQUAT)),
                AppliedChange(day(8), day(4), ChangeKind.SECOND_SET, st(ROW)),
            ),
            r.changes,
        )
    }

    @Test
    fun apply_oneMoreRep() {
        val r = applySuggestion(S, Suggestion.OneMoreRep(CHAIR_SQUAT, 9, "r"), day(4), day(1))
        assertEquals(9, r.state.exercises.getValue(CHAIR_SQUAT).target)
        assertEquals(listOf(AppliedChange(day(4), day(1), ChangeKind.REP, st(CHAIR_SQUAT))), r.changes)
    }

    @Test
    fun apply_harderVariantNamed() {
        val state = S.with(st(WALL_PUSH_UP, sets = 2, target = 10))
        val r = applySuggestion(state, Suggestion.HarderVariant(WALL_PUSH_UP, 1, "high fixed counter", "r"), day(9), day(8))
        assertEquals(ExerciseState(WALL_PUSH_UP, 1, "high fixed counter", 2, 6), r.state.exercises.getValue(WALL_PUSH_UP))
        assertEquals(ChangeKind.VARIANT, r.changes.single().kind)
    }

    @Test
    fun apply_harderVariantCustomLabel() {
        val state = S.with(st(ROW, sets = 2, target = 12))
        val r = applySuggestion(state, Suggestion.HarderVariant(ROW, 1, null, "r"), day(9), day(8), customLabel = "red band")
        assertEquals(ExerciseState(ROW, 1, "red band", 2, 8), r.state.exercises.getValue(ROW))
    }

    @Test
    fun apply_stepBackTargetMinusOne() {
        val r = applySuggestion(S, Suggestion.StepBack(CHAIR_SQUAT, Easing.TargetMinusOne(7), "r"), day(4), day(1))
        assertEquals(7, r.state.exercises.getValue(CHAIR_SQUAT).target)
        assertEquals(ChangeKind.EASE, r.changes.single().kind)
    }

    @Test
    fun apply_restore() {
        val before = st(WALL_PUSH_UP, rung = 0, sets = 2, target = 10)
        val state = S.with(st(WALL_PUSH_UP, rung = 1, sets = 2, target = 6))
        val r = applySuggestion(state, Suggestion.StepBack(WALL_PUSH_UP, Easing.Restore(before), "r"), day(5), day(4))
        assertEquals(before, r.state.exercises.getValue(WALL_PUSH_UP))
    }

    @Test
    fun apply_easeAll() {
        val state = S.with(st(CHAIR_SQUAT, sets = 2), st(DEAD_BUG, rung = 1, target = 4))
        val ease = Suggestion.EaseAll(
            mapOf(CHAIR_SQUAT to Easing.BackToOneSet, DEAD_BUG to Easing.EasierVariant(0, "feet on floor")),
            "r",
        )
        val r = applySuggestion(state, ease, day(5), day(4))
        assertEquals(1, r.state.exercises.getValue(CHAIR_SQUAT).sets)
        assertEquals(ExerciseState(DEAD_BUG, 0, "feet on floor", 1, 4), r.state.exercises.getValue(DEAD_BUG))
        assertEquals(2, r.changes.size)
        assertTrue(r.changes.all { it.kind == ChangeKind.EASE_ALL })
    }

    @Test
    fun apply_walkAndBalance() {
        val walk = applySuggestion(S, Suggestion.LongerWalk(20, "r"), day(15), null)
        assertEquals(20, walk.state.walkMinutes)
        assertEquals(ChangeKind.WALK, walk.changes.single().kind)
        assertNull(walk.changes.single().before)
        val balance = applySuggestion(S, Suggestion.LongerBalance(20, "r"), day(4), day(1))
        assertEquals(20, balance.state.balanceSeconds)
        assertEquals(ChangeKind.BALANCE, balance.changes.single().kind)
    }

    @Test
    fun apply_doctorNoteChangesNothing() {
        val r = applySuggestion(S, Suggestion.DoctorNote("r"), day(4), null)
        assertEquals(S, r.state)
        assertTrue(r.changes.isEmpty())
    }
}
