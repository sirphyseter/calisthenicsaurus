package app.aloyplan.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuardsTest {
    @Test
    fun clamp_outOfRange() {
        val c = clampState(ExerciseState(ExerciseId.CHAIR_SQUAT, -2, null, 5, 40))
        assertEquals(0, c.rung)
        assertEquals(2, c.sets)
        assertEquals(10, c.target)
    }

    @Test
    fun clamp_low() {
        val c = clampState(ExerciseState(ExerciseId.ROW, 0, null, 0, 1))
        assertEquals(1, c.sets)
        assertEquals(8, c.target)
    }

    @Test
    fun validateWalk_bounds() {
        assertFalse(validateWalk(D0, 0, D0))
        assertTrue(validateWalk(D0, 1, D0))
        assertTrue(validateWalk(D0, 300, D0))
        assertFalse(validateWalk(D0, 301, D0))
        assertFalse(validateWalk(D0.plusDays(1), 15, D0))
    }
}

class StrengthDaysTest {
    @Test
    fun twoDaysAtLeastTwoApart() {
        assertTrue(strengthDaysValid(setOf(java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.SATURDAY)))
        assertTrue(strengthDaysValid(setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.WEDNESDAY)))
    }

    @Test
    fun neighbouringDaysRejected() {
        assertFalse(strengthDaysValid(setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY)))
        assertFalse(strengthDaysValid(setOf(java.time.DayOfWeek.SUNDAY, java.time.DayOfWeek.MONDAY)))
    }

    @Test
    fun needsExactlyTwoDays() {
        assertFalse(strengthDaysValid(setOf(java.time.DayOfWeek.MONDAY)))
        assertFalse(strengthDaysValid(emptySet()))
    }
}
