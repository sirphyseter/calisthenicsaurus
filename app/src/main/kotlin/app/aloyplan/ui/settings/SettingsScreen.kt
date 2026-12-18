package app.aloyplan.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aloyplan.rules.Plan
import app.aloyplan.rules.strengthDaysValid
import app.aloyplan.ui.Body
import app.aloyplan.ui.DAYS_TOO_CLOSE
import app.aloyplan.ui.Label
import app.aloyplan.ui.PlainCard
import app.aloyplan.ui.ReminderSwitch
import app.aloyplan.ui.RowTypePicker
import app.aloyplan.ui.ScreenColumn
import app.aloyplan.ui.Stepper
import app.aloyplan.ui.StrengthDayPicker
import app.aloyplan.ui.Title
import app.aloyplan.ui.appViewModel

@Composable
fun SettingsScreen() {
    val vm = appViewModel { app, _ -> SettingsViewModel(app.repository) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val state = ui ?: return
    val settings = state.settings
    var days by rememberSaveable { mutableStateOf(settings.strengthDays.sorted()) }

    ScreenColumn {
        Title("Settings")

        Label("Rows with")
        RowTypePicker(settings.rowType) { vm.save(settings.copy(rowType = it)) }

        Label("Two strength days")
        StrengthDayPicker(days) { picked ->
            days = picked
            if (strengthDaysValid(picked.toSet())) vm.save(settings.copy(strengthDays = picked.toSet()))
        }
        if (days.size == 2 && !strengthDaysValid(days.toSet())) Body(DAYS_TOO_CLOSE)

        ReminderSwitch(settings.reminderOn) { vm.save(settings.copy(reminderOn = it)) }
        if (settings.reminderOn) {
            Label("Reminder time")
            Stepper(
                "Reminder time", settings.reminderMinuteOfDay, 0..(23 * 60 + 30),
                { vm.save(settings.copy(reminderMinuteOfDay = it)) }, step = 30,
                format = { "%d:%02d".format(it / 60, it % 60) },
            )
        }

        Label("Rest timer")
        Stepper("Rest timer", settings.restSeconds, 60..180, { vm.save(settings.copy(restSeconds = it)) }, step = 15, format = { "$it s" })

        Label("Walk target")
        Stepper("Walk target", state.state.walkMinutes, 5..120, vm::setWalkMinutes, step = 5, format = { "$it min" })

        Title("Exercises")
        Body("The app normally changes these through suggestions. Change them by hand only if they no longer match what you do.")
        Plan.exercises.forEach { spec ->
            val s = state.state.exercises.getValue(spec.id)
            PlainCard {
                Text(spec.name, style = MaterialTheme.typography.titleMedium)
                Label("Variant: ${Plan.label(s)}")
                Stepper("${spec.name} variant", s.rung, 0..9, { vm.setExercise(s.copy(rung = it, rungLabel = null)) }, format = { "Step ${it + 1}" })
                if (s.rung >= spec.ladder.size) {
                    OutlinedTextField(
                        value = s.rungLabel.orEmpty(),
                        onValueChange = { vm.setExercise(s.copy(rungLabel = it.ifBlank { null })) },
                        label = { Text("Describe this step") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Label("Sets")
                Stepper("${spec.name} sets", s.sets, 1..2, { vm.setExercise(s.copy(sets = it)) })
                Label("Target reps" + if (spec.perSide) " per side" else "")
                Stepper("${spec.name} target", s.target, spec.range.min..spec.range.max, { vm.setExercise(s.copy(target = it)) })
            }
        }
    }
}
