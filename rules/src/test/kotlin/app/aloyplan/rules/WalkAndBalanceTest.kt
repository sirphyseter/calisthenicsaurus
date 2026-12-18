package app.aloyplan.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WalkAndBalanceTest {
    /** Every exercise at the top of its range with one set, so no strength step-up can fire from a BARELY session. */
    private val atMax = PlanState(
        Plan.exercises.associate { it.id to st(it.id, target = it.range.max) },
        Plan.BALANCE_START,
        Plan.WALK_START,
    )
    private val barely = clean(atMax).map { it.copy(reserve = Reserve.BARELY) }
    private val quiet = listOf(session(day(1), barely))
    private val goodWalks = listOf(WalkRecord(day(2), 15), WalkRecord(day(5), 15), WalkRecord(day(9), 15), WalkRecord(day(12), 20))

    @Test
    fun walk_twoWeeksAtTarget() {
        val out = suggest(input(day(15), quiet, atMax, walks = goodWalks))
        val walk = out.of<Suggestion.LongerWalk>().single()
        assertEquals(Suggestion.LongerWalk(20, "two weeks with at least two walks of 15 min"), walk)
        assertEquals("walk", walk.key)
    }

    @Test
    fun walk_shortWalksDoNotCount() {
        val walks = goodWalks.dropLast(1) + WalkRecord(day(12), 10)
        assertTrue(suggest(input(day(15), quiet, atMax, walks = walks)).of<Suggestion.LongerWalk>().isEmpty())
    }

    @Test
    fun walk_notInFirstTwoWeeks() {
        assertTrue(suggest(input(day(14), quiet, atMax, walks = goodWalks)).of<Suggestion.LongerWalk>().isEmpty())
    }

    @Test
    fun walk_notWithStrengthStepUp() {
        val out = suggest(input(day(15), listOf(session(day(1), clean(S))), walks = goodWalks))
        assertTrue(out.isStrengthStepUp())
        assertTrue(out.of<Suggestion.LongerWalk>().isEmpty())
    }

    @Test
    fun walk_notInWeekWithAppliedStrength() {
        val applied = listOf(AppliedChange(day(15), day(1), ChangeKind.REP, st(ExerciseId.CHAIR_SQUAT)))
        val out = suggest(input(day(15), quiet, atMax, walks = goodWalks, applied = applied))
        assertTrue(out.of<Suggestion.LongerWalk>().isEmpty())
    }

    @Test
    fun strength_pausedAfterWalkStep() {
        val applied = listOf(AppliedChange(day(15), null, ChangeKind.WALK, null))
        val sessions = listOf(session(day(1), clean(S)), session(day(15), clean(S)))
        val out = suggest(input(day(16), sessions, applied = applied))
        assertFalse(out.isStrengthStepUp())
    }

    @Test
    fun balance_plusFive() {
        val balance = BalanceResult(15, listOf(15, 15, 16, 15))
        val out = suggest(input(day(4), listOf(session(day(1), clean(S), balance = balance))))
        val b = out.of<Suggestion.LongerBalance>().single()
        assertEquals(Suggestion.LongerBalance(20, "15 s held in all four rounds"), b)
        assertEquals("balance", b.key)
    }

    @Test
    fun balance_needsAllFourRounds() {
        val balance = BalanceResult(15, listOf(15, 15, 12, 15))
        val out = suggest(input(day(4), listOf(session(day(1), clean(S), balance = balance))))
        assertTrue(out.of<Suggestion.LongerBalance>().isEmpty())
    }

    @Test
    fun balance_capAt30() {
        val state = S.copy(balanceSeconds = 30)
        val balance = BalanceResult(30, listOf(30, 30, 30, 30))
        val out = suggest(input(day(4), listOf(session(day(1), clean(state), balance = balance)), state))
        assertTrue(out.of<Suggestion.LongerBalance>().isEmpty())
    }

    @Test
    fun walk_notTwiceInOneWeek() {
        val longWalks = listOf(2, 5, 9, 12).map { WalkRecord(day(it), 30) }
        val applied = listOf(AppliedChange(day(15), null, ChangeKind.WALK, null))
        val out = suggest(input(day(16), quiet, atMax.copy(walkMinutes = 20), walks = longWalks, applied = applied))
        assertTrue(out.of<Suggestion.LongerWalk>().isEmpty())
    }
}
