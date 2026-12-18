package app.aloyplan.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.aloyplan.data.RowType
import app.aloyplan.rules.strengthDaysValid
import app.aloyplan.ui.BigButton
import app.aloyplan.ui.Body
import app.aloyplan.ui.DAYS_TOO_CLOSE
import app.aloyplan.ui.Label
import app.aloyplan.ui.ReminderSwitch
import app.aloyplan.ui.RowTypePicker
import app.aloyplan.ui.ScreenColumn
import app.aloyplan.ui.StrengthDayPicker
import app.aloyplan.ui.Title
import app.aloyplan.ui.appViewModel
import java.time.DayOfWeek

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val vm = appViewModel { app, _ -> OnboardingViewModel(app.repository) }
    var rowType by rememberSaveable { mutableStateOf<RowType?>(null) }
    var days by rememberSaveable { mutableStateOf(listOf(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY)) }
    var reminder by rememberSaveable { mutableStateOf(false) }
    val daysOk = strengthDaysValid(days.toSet())

    ScreenColumn {
        Title("Calisthenicsaurus")
        Body("Three questions before the first session. Everything can be changed later in Settings.")

        Label("Rows with")
        RowTypePicker(rowType) { rowType = it }

        Label("Two strength days")
        StrengthDayPicker(days) { days = it }
        if (days.size == 2 && !daysOk) Body(DAYS_TOO_CLOSE)

        ReminderSwitch(reminder) { reminder = it }
        Body("If on, one silent notification the day after a session asks how you are.")

        BigButton("Start", enabled = rowType != null && daysOk) {
            vm.start(rowType!!, days.toSet(), reminder, onDone)
        }
    }
}
