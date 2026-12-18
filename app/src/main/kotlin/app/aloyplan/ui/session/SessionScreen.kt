@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.aloyplan.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aloyplan.content.PlanContent
import app.aloyplan.rules.Energy
import app.aloyplan.rules.LightenChoice
import app.aloyplan.rules.Reserve
import app.aloyplan.ui.BigButton
import app.aloyplan.ui.Body
import app.aloyplan.ui.Bullets
import app.aloyplan.ui.Label
import app.aloyplan.ui.NextDayQuestion
import app.aloyplan.ui.QuietButton
import app.aloyplan.ui.ScreenColumn
import app.aloyplan.ui.Stepper
import app.aloyplan.ui.Title
import app.aloyplan.ui.appViewModel
import kotlinx.coroutines.delay

const val SKIP_ADVICE = "The plan says: skip today and continue later with the same volume."

@Composable
fun SessionScreen(onClose: () -> Unit) {
    val vm = appViewModel { app, saved -> SessionViewModel(app.repository, app.clock, saved) }
    val ui by vm.ui.collectAsStateWithLifecycle()

    // The screen stays on while I train, so the rest timer and the hold count stay visible.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    when (val state = ui) {
        SessionUi.Loading -> Unit
        SessionUi.Closed -> LaunchedEffect(Unit) { onClose() }
        is SessionUi.EnergyCheck -> ScreenColumn {
            state.pendingNextDay?.let { pending ->
                NextDayQuestion("How was the day after the last session?") { answer, note ->
                    vm.answerNextDay(pending, answer, note)
                }
                TextButton(onClick = { vm.skipNextDay() }) { Text("Skip this question") }
            }
            Title("How is your energy today?")
            BigButton("Good") { vm.energy(Energy.GOOD) }
            QuietButton("Tired but otherwise fine") { vm.energy(Energy.TIRED) }
            QuietButton("Very exhausted or ill") { vm.energy(Energy.EXHAUSTED) }
            TextButton(onClick = onClose) { Text("Back") }
        }
        SessionUi.TiredChoice -> ScreenColumn {
            Title("Tired but otherwise fine")
            Body("The plan says: stay at one set or pick an easier variant.")
            BigButton("One set per exercise today") { vm.start(Energy.TIRED, LightenChoice.ONE_SET) }
            QuietButton("Easier variants today") { vm.start(Energy.TIRED, LightenChoice.EASIER_VARIANT) }
            QuietButton("As planned") { vm.start(Energy.TIRED, LightenChoice.AS_PLANNED) }
        }
        SessionUi.ExhaustedChoice -> ScreenColumn {
            Title("Very exhausted or ill")
            Body(SKIP_ADVICE)
            BigButton("Skip today") { vm.skipToday() }
            QuietButton("Train lightly anyway") { vm.start(Energy.EXHAUSTED, LightenChoice.ONE_SET) }
        }
        SessionUi.WarmUp -> ScreenColumn {
            Title("Warm-up")
            Body(PlanContent.warmUpNote)
            Bullets(PlanContent.warmUp)
            BigButton("Next") { vm.warmUpDone() }
            TextButton(onClick = { vm.leave() }) { Text("End session") }
        }
        is SessionUi.Exercise -> ExerciseStep(state, vm)
        is SessionUi.ReserveQuestion -> ScreenColumn {
            Label(state.name)
            Title("Still 2–3 clean reps in reserve?")
            BigButton("Yes") { vm.reserve(Reserve.YES) }
            QuietButton("Barely") { vm.reserve(Reserve.BARELY) }
        }
        is SessionUi.StopNote -> ScreenColumn {
            Label(state.name)
            Title("Stop exercise")
            Body(PlanContent.stopNote)
            BigButton("Next exercise") { vm.stopExercise(endSession = false) }
            QuietButton("End session") { vm.stopExercise(endSession = true) }
            TextButton(onClick = { vm.keepGoing() }) { Text("Continue this exercise") }
        }
        is SessionUi.Rest -> RestTimer(state.endsAtMillis, vm::nowMillis, onOver = { vm.restOver() }, onExtend = { vm.extendRest() })
        is SessionUi.Balance -> BalanceStep(state, vm)
        is SessionUi.Summary -> ScreenColumn {
            Title("Session logged")
            Bullets(state.lines)
            BigButton("Done") { vm.finish() }
        }
    }
}

@Composable
private fun ExerciseStep(state: SessionUi.Exercise, vm: SessionViewModel) {
    var reps by rememberSaveable(state.index, state.setNumber) { mutableIntStateOf(state.target) }
    var extra by rememberSaveable(state.index) { mutableStateOf(state.extraPreset) }
    var openSection by rememberSaveable(state.index) { mutableStateOf("") }

    ScreenColumn {
        Label("${state.index + 1} / ${state.count} · Set ${state.setNumber} of ${state.sets}")
        Title(state.name)
        Body("Target: ${state.target} reps" + if (state.perSide) " per side" else "")
        Body("Variant: ${state.variant}")

        Stepper("Reps", reps, 0..50, { reps = it }, modifier = Modifier.align(Alignment.CenterHorizontally), large = true)

        state.extraLabel?.let { label ->
            OutlinedTextField(
                value = extra,
                onValueChange = { extra = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        BigButton("Set done") { vm.setDone(reps, extra.takeIf { state.extraLabel != null }) }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("How to", "Easier", "Harder later").forEach { name ->
                FilterChip(
                    selected = openSection == name,
                    onClick = { openSection = if (openSection == name) "" else name },
                    label = { Text(name) },
                )
            }
        }
        when (openSection) {
            "How to" -> {
                Bullets(state.text.steps, numbered = true)
                if (state.text.notes.isNotEmpty()) Bullets(state.text.notes)
            }
            "Easier" -> Body(state.text.easier)
            "Harder later" -> Body(state.text.harderLater)
        }

        TextButton(onClick = { vm.askToStop() }) { Text("Stop exercise (pain / feeling unwell)") }
        TextButton(onClick = { vm.leave() }) { Text("End session") }
    }
}

private val SUPPORT = listOf("Hand on wall", "Fingertips", "Free")

@Composable
private fun BalanceStep(state: SessionUi.Balance, vm: SessionViewModel) {
    var support by rememberSaveable { mutableStateOf(SUPPORT.first()) }
    var startedAt by rememberSaveable(state.round, state.leftSide) { mutableLongStateOf(0L) }
    var elapsed by remember(state.round, state.leftSide) { mutableIntStateOf(0) }
    var logged by remember(state.round, state.leftSide) { mutableStateOf(false) }
    val running = startedAt > 0L
    fun log(seconds: Int) {
        if (logged) return
        logged = true
        vm.balanceDone(seconds, support)
    }

    LaunchedEffect(startedAt) {
        if (!running) return@LaunchedEffect
        while (true) {
            elapsed = ((vm.nowMillis() - startedAt) / 1000).toInt()
            if (elapsed >= state.targetSeconds) break
            delay(250)
        }
        log(state.targetSeconds)
    }

    ScreenColumn {
        Label("One-leg stand · round ${state.round} of 2 · ${if (state.leftSide) "left" else "right"} leg")
        Title("Hold for ${state.targetSeconds} s")
        Text(
            "${(state.targetSeconds - elapsed).coerceAtLeast(0)} s",
            style = MaterialTheme.typography.displayLarge,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SUPPORT.forEach { name ->
                FilterChip(selected = support == name, onClick = { support = name }, label = { Text(name) })
            }
        }
        if (running) {
            BigButton("Put foot down") { log(elapsed) }
        } else {
            BigButton("Start hold") { startedAt = vm.nowMillis() }
            Bullets(PlanContent.oneLegStand.steps, numbered = true)
        }
        QuietButton("Finish without one-leg stand") { vm.finishWithoutBalance() }
        TextButton(onClick = { vm.leave() }) { Text("End session") }
    }
}
