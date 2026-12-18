package app.aloyplan

import app.aloyplan.data.BalanceLogEntity
import app.aloyplan.data.ExerciseLogEntity
import app.aloyplan.data.ExerciseLogFull
import app.aloyplan.data.SessionEntity
import app.aloyplan.data.SessionFull
import app.aloyplan.data.SetLogEntity
import app.aloyplan.data.toHistoryRow
import app.aloyplan.data.toOpenSession
import app.aloyplan.data.toRecord
import app.aloyplan.rules.BalanceResult
import app.aloyplan.rules.Energy
import app.aloyplan.rules.ExerciseId
import app.aloyplan.rules.ExerciseResult
import app.aloyplan.rules.LightenChoice
import app.aloyplan.rules.NextDay
import app.aloyplan.rules.Reserve
import app.aloyplan.rules.SessionStatus
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class MappersTest {
    private val date = LocalDate.of(2027, 1, 6)
    private val session = SessionEntity(
        id = 1, date = date, startedAt = LocalDateTime.of(2027, 1, 6, 18, 0), energy = Energy.GOOD,
        lightenChoice = LightenChoice.AS_PLANNED, status = SessionStatus.COMPLETE, warmUpDone = true,
        nextDay = NextDay.MORE_TIRED, nextDayNote = "slept badly", balanceSupport = "Fingertips",
    )
    private val full = SessionFull(
        session,
        exercises = listOf(
            // stored out of order on purpose
            ExerciseLogFull(
                ExerciseLogEntity(2, 1, ExerciseId.WALL_PUSH_UP, 1, 0, null, "kitchen counter", 1, 8, null, true),
                emptyList(),
            ),
            ExerciseLogFull(
                ExerciseLogEntity(1, 1, ExerciseId.CHAIR_SQUAT, 0, 0, null, null, 2, 8, Reserve.YES, false),
                listOf(SetLogEntity(2, 1, 2, 7), SetLogEntity(1, 1, 1, 8)),
            ),
        ),
        balance = listOf(
            BalanceLogEntity(2, 1, 1, 14, 15), BalanceLogEntity(1, 1, 0, 15, 15),
            BalanceLogEntity(3, 1, 2, 15, 15), BalanceLogEntity(4, 1, 3, 16, 15),
        ),
    )

    @Test
    fun mapsSessionToRecord() {
        val r = full.toRecord()
        assertEquals(date, r.date)
        assertEquals(SessionStatus.COMPLETE, r.status)
        assertEquals(NextDay.MORE_TIRED, r.nextDay)
        assertEquals(
            listOf(
                ExerciseResult(ExerciseId.CHAIR_SQUAT, 0, 2, 8, listOf(8, 7), Reserve.YES, false),
                ExerciseResult(ExerciseId.WALL_PUSH_UP, 0, 1, 8, emptyList(), null, true),
            ),
            r.results,
        )
        assertEquals(BalanceResult(15, listOf(15, 14, 15, 16)), r.balance)
    }

    @Test
    fun mapsSessionToHistoryRow() {
        val row = full.toHistoryRow()
        assertEquals("8 / 7 (with hands if needed)", row.cells[ExerciseId.CHAIR_SQUAT])
        assertEquals("stopped", row.cells[ExerciseId.WALL_PUSH_UP])
        assertEquals("15, 14, 15, 16 s (Fingertips)", row.balance)
        assertEquals("slept badly", row.note)
        assertEquals(Energy.GOOD, row.energy)
    }

    @Test
    fun mapsSessionToOpenSession() {
        val open = full.toOpenSession()
        assertEquals(listOf(ExerciseId.CHAIR_SQUAT, ExerciseId.WALL_PUSH_UP), open.planned.map { it.id })
        assertEquals(listOf(8, 7), open.logged[0].reps)
        assertEquals(true, open.logged[1].stopped)
        assertEquals(4, open.balanceLogged)
        assertEquals(true, open.warmUpDone)
    }

    @Test
    fun noBalanceLogs_noBalanceResult() {
        assertEquals(null, full.copy(balance = emptyList()).toRecord().balance)
    }
}
