package app.aloyplan.rules

import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryCsvTest {
    private fun row(status: SessionStatus = SessionStatus.COMPLETE, note: String = "", cells: Map<ExerciseId, String> = emptyMap()) =
        HistoryRow(D0, status, Energy.GOOD, cells, "15, 15, 15, 15 s", NextDay.AS_USUAL, note)

    @Test
    fun cell_format() {
        assertEquals("8 / 8 (at the wall; kitchen counter)", historyCell(listOf(8, 8), "at the wall", "kitchen counter"))
        assertEquals("8 / 8 (at the wall)", historyCell(listOf(8, 8), "at the wall", null))
        assertEquals("8 (at the wall)", historyCell(listOf(8), "at the wall", "  "))
    }

    @Test
    fun csv_headerAndQuoting() {
        val lines = historyCsv(listOf(row(note = "He said \"ok\", fine"))).split("\n")
        assertEquals("date,status,energy,chair_squat,wall_push_up,row,glute_bridge,dead_bug,balance,next_day,note", lines[0])
        assertEquals(
            "2027-01-06,complete,good,,,,,,\"15, 15, 15, 15 s\",as_usual,\"He said \"\"ok\"\", fine\"",
            lines[1],
        )
    }

    @Test
    fun csv_cellsInPlanOrder() {
        val cells = mapOf(ExerciseId.ROW to "10 (standard; red band)", ExerciseId.CHAIR_SQUAT to "8 / 8 (without hands)")
        val line = historyCsv(listOf(row(cells = cells))).split("\n")[1]
        assertEquals("2027-01-06,complete,good,8 / 8 (without hands),,10 (standard; red band),,,\"15, 15, 15, 15 s\",as_usual,", line)
    }

    @Test
    fun csv_skippedRow() {
        val skipped = HistoryRow(D0, SessionStatus.SKIPPED, Energy.EXHAUSTED, emptyMap(), "", null, "")
        assertEquals("2027-01-06,skipped,exhausted,,,,,,,,", historyCsv(listOf(skipped)).split("\n")[1])
    }

    @Test
    fun csv_noRows() {
        assertEquals("date,status,energy,chair_squat,wall_push_up,row,glute_bridge,dead_bug,balance,next_day,note\n", historyCsv(emptyList()))
    }
}
