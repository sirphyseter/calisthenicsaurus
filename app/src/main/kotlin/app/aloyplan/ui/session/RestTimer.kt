package app.aloyplan.ui.session

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.aloyplan.rules.restRemaining
import app.aloyplan.ui.Body
import app.aloyplan.ui.BigButton
import app.aloyplan.ui.QuietButton
import app.aloyplan.ui.ScreenColumn
import app.aloyplan.ui.Title
import kotlinx.coroutines.delay

/** Counts down to [endsAtMillis]. The end time is stored, so the count is right after the app was away. */
@Composable
fun RestTimer(endsAtMillis: Long, nowMillis: () -> Long, onOver: () -> Unit, onExtend: () -> Unit) {
    var remaining by remember(endsAtMillis) { mutableIntStateOf(restRemaining(endsAtMillis, nowMillis())) }
    val context = LocalContext.current
    LaunchedEffect(endsAtMillis) {
        while (true) {
            remaining = restRemaining(endsAtMillis, nowMillis())
            if (endsAtMillis <= nowMillis()) break
            delay(250)
        }
        vibrateOnce(context)
        onOver()
    }
    ScreenColumn {
        Title("Rest")
        Text("%d:%02d".format(remaining / 60, remaining % 60), style = MaterialTheme.typography.displayLarge)
        Body("About 60–120 seconds. Longer if needed.")
        BigButton("Skip", onClick = onOver)
        QuietButton("+30 s", onClick = onExtend)
    }
}
