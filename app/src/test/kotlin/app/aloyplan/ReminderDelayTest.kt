package app.aloyplan

import app.aloyplan.reminder.reminderDelayMillis
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderDelayTest {
    private val session = LocalDate.of(2027, 1, 6)

    @Test
    fun delay_nextMorning() {
        val now = LocalDateTime.of(2027, 1, 6, 19, 0)
        assertEquals(15 * 60 * 60 * 1000L, reminderDelayMillis(now, session, 600))
    }

    @Test
    fun delay_neverNegative() {
        val now = LocalDateTime.of(2027, 1, 8, 12, 0)
        assertEquals(0L, reminderDelayMillis(now, session, 600))
    }
}
