package app.aloyplan.rules

import app.aloyplan.rules.ExerciseId.CHAIR_SQUAT
import app.aloyplan.rules.ExerciseId.DEAD_BUG
import app.aloyplan.rules.ExerciseId.GLUTE_BRIDGE
import app.aloyplan.rules.ExerciseId.ROW
import app.aloyplan.rules.ExerciseId.WALL_PUSH_UP
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StepUpTest {
    @Test
    fun noSessions_noSuggestions() {
        assertEquals(emptyList(), suggest(input(D0, emptyList())))
    }

    @Test
    fun secondSet_notBeforeDay8() {
        val out = suggest(input(day(7), listOf(session(day(1), clean(S)), session(day(4), clean(S)))))
        assertTrue(out.of<Suggestion.AddSecondSet>().isEmpty())
    }

    @Test
    fun secondSet_firstBatchOnDay8() {
        val out = suggest(input(day(8), listOf(session(day(1), clean(S)), session(day(4), clean(S)))))
        val s = out.of<Suggestion.AddSecondSet>().single()
        assertEquals(listOf(CHAIR_SQUAT, WALL_PUSH_UP, ROW), s.ids)
        assertEquals("last session clean, next day fine", s.reason)
        assertEquals("second-set", s.key)
    }

    @Test
    fun secondSet_onlyExercisesWithReserve() {
        val barely = clean(S).with(res(st(CHAIR_SQUAT), 8, reserve = Reserve.BARELY))
        val out = suggest(input(day(8), listOf(session(day(1), clean(S)), session(day(4), barely))))
        assertEquals(listOf(WALL_PUSH_UP, ROW, GLUTE_BRIDGE), out.of<Suggestion.AddSecondSet>().single().ids)
    }

    @Test
    fun secondSet_secondBatchWaitsSevenDays() {
        val state = S.with(st(CHAIR_SQUAT, sets = 2), st(WALL_PUSH_UP, sets = 2), st(ROW, sets = 2))
        val applied = listOf(CHAIR_SQUAT, WALL_PUSH_UP, ROW).map {
            AppliedChange(day(8), day(4), ChangeKind.SECOND_SET, st(it))
        }
        val sessions = listOf(session(day(1), clean(S)), session(day(11), clean(state)))
        assertTrue(suggest(input(day(14), sessions, state, applied = applied)).of<Suggestion.AddSecondSet>().isEmpty())
        val later = suggest(input(day(15), sessions, state, applied = applied)).of<Suggestion.AddSecondSet>().single()
        assertEquals(listOf(GLUTE_BRIDGE, DEAD_BUG), later.ids)
    }

    @Test
    fun secondSet_winsOverRep() {
        val out = suggest(input(day(8), listOf(session(day(1), clean(S)), session(day(4), clean(S)))))
        val repIds = out.of<Suggestion.OneMoreRep>().map { it.id }
        assertTrue(listOf(CHAIR_SQUAT, WALL_PUSH_UP, ROW).none { it in repIds })
    }

    @Test
    fun rep_plusOne() {
        val out = suggest(input(day(4), listOf(session(day(1), clean(S))))).of<Suggestion.OneMoreRep>()
        assertEquals(
            mapOf(CHAIR_SQUAT to 9, WALL_PUSH_UP to 9, ROW to 11, GLUTE_BRIDGE to 11, DEAD_BUG to 6),
            out.associate { it.id to it.newTarget },
        )
        val squat = out.first { it.id == CHAIR_SQUAT }
        assertEquals("8 reps in every set with reserve", squat.reason)
        assertEquals("rep:CHAIR_SQUAT", squat.key)
    }

    @Test
    fun rep_notAboveMax() {
        val state = S.with(st(CHAIR_SQUAT, target = 10))
        val out = suggest(input(day(4), listOf(session(day(1), clean(state))), state))
        assertTrue(out.touching(CHAIR_SQUAT).isEmpty())
    }

    @Test
    fun rep_needsEverySet() {
        val squat = st(CHAIR_SQUAT, sets = 2)
        val state = S.with(squat)
        val out = suggest(input(day(4), listOf(session(day(1), clean(state).with(res(squat, 8, 7)))), state))
        assertTrue(out.of<Suggestion.OneMoreRep>().none { it.id == CHAIR_SQUAT })
    }

    @Test
    fun rep_zeroReps() {
        val out = suggest(input(day(4), listOf(session(day(1), clean(S).with(res(st(CHAIR_SQUAT), 0))))))
        assertTrue(out.touching(CHAIR_SQUAT).none {
            it is Suggestion.OneMoreRep || it is Suggestion.AddSecondSet || it is Suggestion.HarderVariant
        })
    }

    @Test
    fun rep_notRepeatedAfterApply() {
        val state = S.with(st(CHAIR_SQUAT, target = 9))
        val out = suggest(input(day(4), listOf(session(day(1), clean(S))), state))
        assertTrue(out.of<Suggestion.OneMoreRep>().none { it.id == CHAIR_SQUAT })
    }

    @Test
    fun variant_needsTwoSessions() {
        val state = S.with(st(WALL_PUSH_UP, sets = 2, target = 10))
        val one = listOf(session(day(1), clean(S)), session(day(4), clean(state)))
        assertTrue(suggest(input(day(5), one, state)).of<Suggestion.HarderVariant>().isEmpty())
        val two = one + session(day(8), clean(state))
        val v = suggest(input(day(9), two, state)).of<Suggestion.HarderVariant>().single()
        assertEquals(Suggestion.HarderVariant(WALL_PUSH_UP, 1, "high fixed counter", "10 reps twice with reserve"), v)
        assertEquals("variant:WALL_PUSH_UP", v.key)
    }

    @Test
    fun variant_genericAboveLadder() {
        val state = S.with(st(ROW, sets = 2, target = 12))
        val sessions = listOf(session(day(1), clean(state)), session(day(4), clean(state)))
        val v = suggest(input(day(5), sessions, state)).of<Suggestion.HarderVariant>().single()
        assertEquals(ROW, v.id)
        assertEquals(1, v.newRung)
        assertEquals(null, v.namedLabel)
    }

    @Test
    fun variant_skippedSessionIsNeutral() {
        val state = S.with(st(WALL_PUSH_UP, sets = 2, target = 10))
        val sessions = listOf(
            session(day(1), clean(state)),
            session(day(4), emptyList(), SessionStatus.SKIPPED, nextDay = null),
            session(day(8), clean(state)),
        )
        assertEquals(1, suggest(input(day(9), sessions, state)).of<Suggestion.HarderVariant>().size)
    }

    @Test
    fun variant_lightenedSessionIsNeutral() {
        val state = S.with(st(WALL_PUSH_UP, sets = 2, target = 10))
        val light = clean(state).with(ExerciseResult(WALL_PUSH_UP, 0, 1, 10, listOf(10), Reserve.YES, false))
        val sessions = listOf(
            session(day(1), clean(state)),
            session(day(4), light, SessionStatus.LIGHTENED),
            session(day(8), clean(state)),
        )
        assertEquals(1, suggest(input(day(9), sessions, state)).of<Suggestion.HarderVariant>().size)
    }

    @Test
    fun missingNextDay_blocksStepUps() {
        val balance = BalanceResult(15, listOf(15, 15, 15, 15))
        val out = suggest(input(day(8), listOf(session(day(1), clean(S)), session(day(4), clean(S), nextDay = null, balance = balance))))
        out.assertNoStepUp()
    }

    @Test
    fun stoppedExercise_noStepUp() {
        val stopped = res(st(CHAIR_SQUAT), reserve = null, stopped = true)
        val out = suggest(input(day(4), listOf(session(day(1), clean(S).with(stopped)))))
        assertTrue(out.touching(CHAIR_SQUAT).isEmpty())
    }

    @Test
    fun declined_sameWeekSuppressed() {
        val declined = listOf(Declined("rep:DEAD_BUG", day(4)))
        val week1 = suggest(input(day(5), listOf(session(day(1), clean(S))), declined = declined))
        assertTrue(week1.of<Suggestion.OneMoreRep>().none { it.id == DEAD_BUG })
        val sessions = listOf(session(day(1), clean(S)), session(day(7), clean(S)))
        val week2 = suggest(input(day(8), sessions, declined = declined))
        assertTrue(week2.of<Suggestion.OneMoreRep>().any { it.id == DEAD_BUG })
    }

    @Test
    fun stepUp_notAfterLaterUnfinishedSession() {
        val stopped = clean(S).with(res(st(CHAIR_SQUAT), reserve = null, stopped = true))
        val sessions = listOf(
            session(day(1), clean(S)),
            session(day(4), stopped, SessionStatus.INCOMPLETE, nextDay = NextDay.MORE_TIRED),
        )
        val out = suggest(input(day(5), sessions))
        assertTrue(out.none { it is Suggestion.OneMoreRep || it is Suggestion.AddSecondSet || it is Suggestion.HarderVariant || it is Suggestion.LongerBalance })
    }

    @Test
    fun rep_notInWeekOfSecondSet() {
        val state = S.with(st(CHAIR_SQUAT, sets = 2))
        val applied = listOf(AppliedChange(day(8), day(4), ChangeKind.SECOND_SET, st(CHAIR_SQUAT)))
        val sessions = listOf(session(day(1), clean(S)), session(day(9), clean(state)))
        val sameWeek = suggest(input(day(10), sessions, state, applied = applied))
        assertTrue(sameWeek.of<Suggestion.OneMoreRep>().none { it.id == CHAIR_SQUAT })
        val nextWeek = suggest(input(day(15), sessions, state, applied = applied))
        assertTrue(nextWeek.of<Suggestion.OneMoreRep>().any { it.id == CHAIR_SQUAT })
    }
}
