package app.aloyplan.ui.history

import android.content.Context
import android.content.Intent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aloyplan.rules.Plan
import app.aloyplan.rules.SessionStatus
import app.aloyplan.ui.Body
import app.aloyplan.ui.Label
import app.aloyplan.ui.NextDayQuestion
import app.aloyplan.ui.PlainCard
import app.aloyplan.ui.QuietButton
import app.aloyplan.ui.ScreenColumn
import app.aloyplan.ui.Title
import app.aloyplan.ui.appViewModel
import app.aloyplan.ui.nextDayText
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale

private val longDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
private val shortDate = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

fun statusText(status: SessionStatus): String? = when (status) {
    SessionStatus.COMPLETE -> null
    SessionStatus.LIGHTENED -> "Lightened session"
    SessionStatus.INCOMPLETE -> "Not finished"
    SessionStatus.SKIPPED -> "Skipped (exhausted)"
}

@Composable
fun HistoryScreen() {
    val vm = appViewModel { app, _ -> HistoryViewModel(app.repository) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val state = ui ?: return
    val context = LocalContext.current
    var editing by remember { mutableStateOf<HistoryItem?>(null) }

    ScreenColumn {
        Title("History")
        if (state.items.isEmpty()) Body("No sessions yet.")
        state.items.forEach { item ->
            val row = item.row
            PlainCard {
                Text(longDate.format(row.date), style = MaterialTheme.typography.titleMedium)
                statusText(row.status)?.let { Body(it) }
                Plan.exercises.forEach { spec ->
                    row.cells[spec.id]?.takeIf { it.isNotEmpty() }?.let { Body("${spec.name}: $it") }
                }
                if (row.balance.isNotEmpty()) Body("One-leg stand: ${row.balance}")
                if (row.status != SessionStatus.SKIPPED) {
                    Body("Next day: " + (row.nextDay?.let(::nextDayText) ?: "not answered"))
                    if (row.note.isNotEmpty()) Body("Note: ${row.note}")
                    if (item.canEditNextDay) TextButton(onClick = { editing = item }) { Text("Change next-day answer") }
                }
            }
        }

        Label("Walks in the last 7 days")
        if (state.walks.isEmpty()) Body("None logged.")
        state.walks.forEach { Body("${shortDate.format(it.date)}: ${it.minutes} min") }

        QuietButton("Share as CSV") { shareCsv(context, state.csv) }
    }

    editing?.let { item ->
        AlertDialog(
            onDismissRequest = { editing = null },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
            text = {
                NextDayQuestion("How were you the day after this session?", item.row.note) { answer, note ->
                    vm.saveNextDay(item.sessionId, answer, note)
                    editing = null
                }
            },
        )
    }
}

private fun shareCsv(context: Context, csv: String) {
    val dir = File(context.cacheDir, "history").apply { mkdirs() }
    val file = File(dir, "aloy-plan-history.csv").apply { writeText(csv) }
    val uri = FileProvider.getUriForFile(context, "app.aloyplan.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share history"))
}
