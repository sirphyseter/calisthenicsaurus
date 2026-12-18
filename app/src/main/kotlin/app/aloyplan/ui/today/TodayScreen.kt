@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.aloyplan.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aloyplan.rules.Suggestion
import app.aloyplan.rules.TodayKind
import app.aloyplan.rules.validateWalk
import app.aloyplan.ui.BigButton
import app.aloyplan.ui.Body
import app.aloyplan.ui.Label
import app.aloyplan.ui.NextDayQuestion
import app.aloyplan.ui.PlainCard
import app.aloyplan.ui.QuietButton
import app.aloyplan.ui.ScreenColumn
import app.aloyplan.ui.Stepper
import app.aloyplan.ui.Title
import app.aloyplan.ui.appViewModel
import app.aloyplan.ui.suggestionTitle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

const val WITHIN_48H_NOTE =
    "Your last session was less than 48 hours ago. The plan leaves 48 hours between sessions."

@Composable
fun TodayScreen(onStartSession: () -> Unit) {
    val vm = appViewModel { app, _ -> TodayViewModel(app.repository) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    val state = ui ?: return
    var walkDialog by rememberSaveable { mutableStateOf(false) }
    var describe by remember { mutableStateOf<Suggestion.HarderVariant?>(null) }

    ScreenColumn {
        state.pendingNextDay?.let { pending ->
            NextDayQuestion("How are you today after training?") { answer, note ->
                vm.saveNextDay(pending.id, answer, note)
            }
        }

        if (state.week > 0) Label("Week ${state.week}")

        when (state.kind) {
            TodayKind.STRENGTH -> Title("Today: strength session · about ${state.minutes} min")
            TodayKind.WALK_OFFER -> Title("A walk, if you like · ${state.walkMinutes} min")
            TodayKind.NOTHING -> Title("Nothing planned today")
        }

        if (state.kind == TodayKind.STRENGTH || state.canResume) {
            PlainCard { state.exercises.forEach { Body(it) } }
        }

        if (state.within48h) Body(WITHIN_48H_NOTE)

        val startLabel = if (state.canResume) "Continue session" else "Start session"
        if (state.kind == TodayKind.STRENGTH || state.canResume) {
            BigButton(startLabel, onClick = onStartSession)
        }

        state.suggestions.forEach { s ->
            SuggestionCard(
                suggestion = s,
                onAccept = {
                    if (s is Suggestion.HarderVariant && s.namedLabel == null) describe = s else vm.accept(s)
                },
                onDecline = { vm.decline(s) },
            )
        }

        QuietButton("Log a walk") { walkDialog = true }
        if (state.kind != TodayKind.STRENGTH && !state.canResume) {
            QuietButton(startLabel, onClick = onStartSession)
        }
    }

    if (walkDialog) {
        WalkDialog(
            today = state.today,
            presetMinutes = state.walkMinutes,
            onSave = { date, minutes ->
                vm.logWalk(date, minutes)
                walkDialog = false
            },
            onDismiss = { walkDialog = false },
        )
    }

    describe?.let { s ->
        DescribeStepDialog(
            onSave = { label ->
                vm.accept(s, label)
                describe = null
            },
            onDismiss = { describe = null },
        )
    }
}

@Composable
private fun SuggestionCard(suggestion: Suggestion, onAccept: () -> Unit, onDecline: () -> Unit) {
    PlainCard {
        if (suggestion is Suggestion.DoctorNote) {
            Body(suggestion.reason)
            OutlinedButton(onAccept) { Text("Understood") }
        } else {
            Label("Suggestion")
            Text(suggestionTitle(suggestion), style = MaterialTheme.typography.titleMedium)
            Body(suggestion.reason)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onAccept) { Text("Accept") }
                OutlinedButton(onDecline) { Text("Not now") }
            }
        }
    }
}

private val chipDate = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)

@Composable
private fun WalkDialog(today: LocalDate, presetMinutes: Int, onSave: (LocalDate, Int) -> Unit, onDismiss: () -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(presetMinutes) }
    var daysAgo by rememberSaveable { mutableIntStateOf(0) }
    val date = today.minusDays(daysAgo.toLong())
    val valid = validateWalk(date, minutes, today)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log a walk") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper("Minutes", minutes, 0..300, { minutes = it }, step = 5, format = { "$it min" })
                if (!valid) Text("Enter 1 to 300 minutes.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..6).forEach { n ->
                        val label = when (n) {
                            0 -> "Today"
                            1 -> "Yesterday"
                            else -> chipDate.format(today.minusDays(n.toLong()))
                        }
                        FilterChip(selected = daysAgo == n, onClick = { daysAgo = n }, label = { Text(label) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(date, minutes) }, enabled = valid) { Text("Save walk") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DescribeStepDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Describe the new step") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("For example: red band, 3 s hold") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank()) { Text("Accept") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
