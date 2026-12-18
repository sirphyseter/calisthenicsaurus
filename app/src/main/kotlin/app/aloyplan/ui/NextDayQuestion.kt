package app.aloyplan.ui

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import app.aloyplan.rules.NextDay

fun nextDayText(answer: NextDay): String = when (answer) {
    NextDay.AS_USUAL -> "As usual"
    NextDay.MORE_TIRED -> "A bit more tired, within limits"
    NextDay.CRASH -> "Clear crash"
}

/** The next-day question with its three answers and an optional note. Used on Today, before a session and in History. */
@Composable
fun NextDayQuestion(question: String, initialNote: String = "", onAnswer: (NextDay, String) -> Unit) {
    var note by rememberSaveable { mutableStateOf(initialNote) }
    PlainCard {
        Body(question)
        NextDay.entries.forEach { answer ->
            QuietButton(nextDayText(answer)) { onAnswer(answer, note) }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
