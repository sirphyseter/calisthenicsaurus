package app.aloyplan.rules

import java.time.LocalDate

/** One session as the history table and the CSV export show it. */
data class HistoryRow(
    val date: LocalDate,
    val status: SessionStatus,
    val energy: Energy?,
    val cells: Map<ExerciseId, String>,
    val balance: String,
    val nextDay: NextDay?,
    val note: String,
)

/** "8 / 8 (at the wall; kitchen counter)" */
fun historyCell(reps: List<Int>, label: String, extra: String?): String {
    val detail = listOfNotNull(label, extra?.trim()?.takeIf { it.isNotEmpty() }).joinToString("; ")
    return "${reps.joinToString(" / ")} ($detail)"
}

private const val CSV_HEADER =
    "date,status,energy,chair_squat,wall_push_up,row,glute_bridge,dead_bug,balance,next_day,note"

private fun csvField(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"${value.replace("\"", "\"\"")}\"" else value

fun historyCsv(rows: List<HistoryRow>): String = buildString {
    append(CSV_HEADER).append('\n')
    for (row in rows) {
        val fields = listOf(
            row.date.toString(),
            row.status.name.lowercase(),
            row.energy?.name?.lowercase().orEmpty(),
        ) + Plan.exercises.map { row.cells[it.id].orEmpty() } + listOf(
            row.balance,
            row.nextDay?.name?.lowercase().orEmpty(),
            row.note,
        )
        append(fields.joinToString(",", transform = ::csvField)).append('\n')
    }
}
