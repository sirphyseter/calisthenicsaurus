package app.aloyplan.rules

import app.aloyplan.rules.ExerciseId.CHAIR_SQUAT
import app.aloyplan.rules.ExerciseId.DEAD_BUG
import app.aloyplan.rules.ExerciseId.GLUTE_BRIDGE
import app.aloyplan.rules.ExerciseId.ROW
import app.aloyplan.rules.ExerciseId.WALL_PUSH_UP
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StepDownTest {
    private val skipped = { n: Int -> session(day(n), emptyList(), SessionStatus.SKIPPED, nextDay = null) }

    @Test
    fun crash_blocksAllStepUps() {
        val balance = BalanceResult(15, listOf(15, 15, 15, 15))
        val out = suggest(input(day(8), listOf(session(day(1), clean(S), nextDay = NextDay.CRASH, balance = balance))))
        assertEquals(1, out.size)
        val ease = out.single() as Suggestion.EaseAll
        assertEquals("clear crash after the last session", ease.reason)
        assertEquals("ease-all", ease.key)
    }

    @Test
    fun crash_easeAllOneStepEach() {
        val state = S.with(
            st(CHAIR_SQUAT, sets = 2, target = 8),
            st(WALL_PUSH_UP, target = 8),
            st(ROW, target = 8),
            st(DEAD_BUG, rung = 1, target = 4),
            st(GLUTE_BRIDGE, target = 8),
        )
        val out = suggest(input(day(4), listOf(session(day(1), clean(state), nextDay = NextDay.CRASH)), state))
        assertEquals(
            mapOf(
                CHAIR_SQUAT to Easing.BackToOneSet,
                WALL_PUSH_UP to Easing.TargetMinusOne(7),
                DEAD_BUG to Easing.EasierVariant(0, "feet on floor"),
            ),
            out.of<Suggestion.EaseAll>().single().changes,
        )
    }

    @Test
    fun crash_restoresAcceptedStepUp() {
        val before = st(CHAIR_SQUAT)
        val state = S.with(st(CHAIR_SQUAT, target = 9))
        val applied = listOf(AppliedChange(day(5), day(4), ChangeKind.REP, before))
        val sessions = listOf(session(day(1), clean(S)), session(day(4), clean(S), nextDay = NextDay.CRASH))
        val ease = suggest(input(day(6), sessions, state, applied = applied)).of<Suggestion.EaseAll>().single()
        assertEquals(Easing.Restore(before), ease.changes[CHAIR_SQUAT])
    }

    @Test
    fun crash_easeAllNotRepeatedAfterAccept() {
        val sessions = listOf(session(day(1), clean(S), nextDay = NextDay.CRASH))
        val ease = suggest(input(day(2), sessions)).of<Suggestion.EaseAll>().single()
        val accepted = applySuggestion(S, ease, day(2), day(1))
        val again = suggest(input(day(2), sessions, accepted.state, applied = accepted.changes))
        assertTrue(again.isEmpty())
    }

    @Test
    fun crash_blockEndsAfterGoodSession() {
        val sessions = listOf(session(day(1), clean(S), nextDay = NextDay.CRASH), session(day(8), clean(S)))
        val out = suggest(input(day(9), sessions))
        assertTrue(out.of<Suggestion.EaseAll>().isEmpty())
        assertTrue(out.isStrengthStepUp())
    }

    @Test
    fun crash_blockHoldsWhileNextAnswerMissing() {
        val sessions = listOf(session(day(1), clean(S), nextDay = NextDay.CRASH), session(day(8), clean(S), nextDay = null))
        val out = suggest(input(day(9), sessions))
        assertTrue(out.of<Suggestion.EaseAll>().isEmpty())
        out.assertNoStepUp()
    }

    @Test
    fun doctorNote_twoOfFour() {
        val sessions = listOf(
            session(day(1), clean(S), nextDay = NextDay.CRASH),
            session(day(4), clean(S)),
            session(day(8), clean(S), nextDay = NextDay.CRASH),
        )
        val note = suggest(input(day(9), sessions)).of<Suggestion.DoctorNote>().single()
        assertEquals("Crashes that repeat or last: get medical advice. Do not try to train through them.", note.reason)
    }

    @Test
    fun doctorNote_notAfterDismiss() {
        val sessions = listOf(
            session(day(1), clean(S), nextDay = NextDay.CRASH),
            session(day(4), clean(S)),
            session(day(8), clean(S), nextDay = NextDay.CRASH),
        )
        val out = suggest(input(day(9), sessions, doctorNoteDismissedOn = day(8)))
        assertTrue(out.of<Suggestion.DoctorNote>().isEmpty())
    }

    @Test
    fun doctorNote_skippedNotCounted() {
        val sessions = listOf(session(day(1), clean(S), nextDay = NextDay.CRASH)) +
            listOf(4, 8, 11, 15).map(skipped) +
            session(day(18), clean(S), nextDay = NextDay.CRASH)
        assertEquals(1, suggest(input(day(19), sessions)).of<Suggestion.DoctorNote>().size)
    }

    @Test
    fun doctorNote_notDeclinable() {
        val sessions = listOf(
            session(day(1), clean(S), nextDay = NextDay.CRASH),
            session(day(4), clean(S), nextDay = NextDay.CRASH),
        )
        val out = suggest(input(day(5), sessions, declined = listOf(Declined("doctor", day(5)))))
        assertEquals(1, out.of<Suggestion.DoctorNote>().size)
    }

    @Test
    fun stepBack_belowMin() {
        val out = suggest(input(day(4), listOf(session(day(1), clean(S).with(res(st(CHAIR_SQUAT), 5))))))
        val back = out.of<Suggestion.StepBack>().single()
        assertEquals(Suggestion.StepBack(CHAIR_SQUAT, Easing.TargetMinusOne(7), "fewer than 6 reps"), back)
        assertEquals("back:CHAIR_SQUAT", back.key)
    }

    @Test
    fun stepBack_newVariantTooHard() {
        val before = st(WALL_PUSH_UP, rung = 0, sets = 2, target = 10)
        val now = st(WALL_PUSH_UP, rung = 1, sets = 2, target = 6)
        val state = S.with(now)
        val applied = listOf(AppliedChange(day(2), day(1), ChangeKind.VARIANT, before))
        val sessions = listOf(session(day(1), clean(S)), session(day(4), clean(state).with(res(now, 5, 4))))
        val back = suggest(input(day(5), sessions, state, applied = applied)).of<Suggestion.StepBack>().single()
        assertEquals(Easing.Restore(before), back.easing)
    }

    @Test
    fun stepBack_barelyTwice() {
        val barely = clean(S).with(res(st(CHAIR_SQUAT), 8, reserve = Reserve.BARELY))
        val one = suggest(input(day(4), listOf(session(day(1), barely))))
        assertTrue(one.of<Suggestion.StepBack>().isEmpty())
        val two = suggest(input(day(5), listOf(session(day(1), barely), session(day(4), barely))))
        val back = two.of<Suggestion.StepBack>().single()
        assertEquals(Suggestion.StepBack(CHAIR_SQUAT, Easing.TargetMinusOne(7), "reserve was barely there twice"), back)
    }

    @Test
    fun stepBack_winsOverStepUp() {
        val out = suggest(input(day(8), listOf(session(day(1), clean(S)), session(day(4), clean(S).with(res(st(CHAIR_SQUAT), 5))))))
        assertEquals(1, out.touching(CHAIR_SQUAT).size)
        assertTrue(out.touching(CHAIR_SQUAT).single() is Suggestion.StepBack)
    }

    @Test
    fun stepBack_stoppedExerciseIgnored() {
        val stopped = res(st(CHAIR_SQUAT), reserve = null, stopped = true)
        val out = suggest(input(day(4), listOf(session(day(1), clean(S).with(stopped)))))
        assertTrue(out.of<Suggestion.StepBack>().isEmpty())
    }

    @Test
    fun stepBack_lightenedIgnored() {
        val low = clean(S).with(res(st(CHAIR_SQUAT), 5))
        val out = suggest(input(day(4), listOf(session(day(1), low, SessionStatus.LIGHTENED))))
        assertTrue(out.of<Suggestion.StepBack>().isEmpty())
    }

    @Test
    fun stepBack_allowedWithoutNextDay() {
        val low = clean(S).with(res(st(CHAIR_SQUAT), 5))
        val out = suggest(input(day(4), listOf(session(day(1), low, nextDay = null))))
        assertEquals(1, out.of<Suggestion.StepBack>().size)
    }

    @Test
    fun crash_easeAllStillOfferedAfterSingleStepBack() {
        val state = S.with(st(CHAIR_SQUAT, target = 7))
        val applied = listOf(AppliedChange(day(2), day(1), ChangeKind.EASE, st(CHAIR_SQUAT)))
        val sessions = listOf(session(day(1), clean(S).with(res(st(CHAIR_SQUAT), 5)), nextDay = NextDay.CRASH))
        val ease = suggest(input(day(2), sessions, state, applied = applied)).of<Suggestion.EaseAll>().single()
        assertTrue(WALL_PUSH_UP in ease.changes)
    }
}
