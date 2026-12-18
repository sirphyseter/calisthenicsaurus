package app.aloyplan.rules

import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalendarTest {
    private val days = setOf(WEDNESDAY, SATURDAY)

    @Test
    fun planWeek_beforeFirstSession() {
        assertEquals(0, planWeek(null, D0))
    }

    @Test
    fun planWeek_sevenDayBlocks() {
        assertEquals(1, planWeek(D0, day(1)))
        assertEquals(1, planWeek(D0, day(7)))
        assertEquals(2, planWeek(D0, day(8)))
        assertEquals(3, planWeek(D0, day(15)))
    }

    @Test
    fun todayKind_strengthDayOpen() {
        assertEquals(TodayKind.STRENGTH, todayKind(D0, days, sessionToday = false, walkToday = false))
    }

    @Test
    fun todayKind_strengthDayDone() {
        assertEquals(TodayKind.WALK_OFFER, todayKind(D0, days, sessionToday = true, walkToday = false))
    }

    @Test
    fun todayKind_restDayWalked() {
        assertEquals(TodayKind.NOTHING, todayKind(day(2), days, sessionToday = false, walkToday = true))
    }

    @Test
    fun within48h() {
        val last = LocalDateTime.of(2027, 1, 6, 18, 0)
        assertTrue(isWithin48h(last, LocalDateTime.of(2027, 1, 8, 17, 59)))
        assertFalse(isWithin48h(last, LocalDateTime.of(2027, 1, 8, 18, 0)))
        assertFalse(isWithin48h(null, LocalDateTime.of(2027, 1, 8, 18, 0)))
    }

    @Test
    fun nextDayDue_acrossMidnight() {
        assertFalse(nextDayDue(D0, D0))
        assertTrue(nextDayDue(D0, D0.plusDays(1)))
        assertTrue(nextDayDue(D0, D0.plusDays(5)))
    }

    @Test
    fun estimatedMinutes_byNumberOfSets() {
        val s = Plan.initialState()
        assertEquals(20, estimatedMinutes(s))
        assertEquals(30, estimatedMinutes(s.with(st(ExerciseId.CHAIR_SQUAT, sets = 2))))
    }

    @Test
    fun initialState_values() {
        val s = Plan.initialState()
        assertEquals(listOf(8, 8, 10, 10, 5), Plan.exercises.map { s.exercises.getValue(it.id).target })
        assertTrue(s.exercises.values.all { it.sets == 1 })
        assertEquals(1, s.exercises.getValue(ExerciseId.DEAD_BUG).rung)
        assertEquals(15, s.balanceSeconds)
        assertEquals(15, s.walkMinutes)
    }
}
