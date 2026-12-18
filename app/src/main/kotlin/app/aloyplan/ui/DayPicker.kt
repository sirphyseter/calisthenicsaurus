@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.aloyplan.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.aloyplan.data.RowType
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

const val DAYS_TOO_CLOSE = "Leave at least 48 hours between the two days."
const val NOTIFICATIONS_OFF = "Notifications are off for this app. The question still appears on Today."

@Composable
fun RowTypePicker(selected: RowType?, onSelect: (RowType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected == RowType.BAND, { onSelect(RowType.BAND) }, label = { Text("Band") })
        FilterChip(selected == RowType.DUMBBELL, { onSelect(RowType.DUMBBELL) }, label = { Text("Dumbbell") })
    }
}

/** Tapping a third day replaces the one picked first. */
@Composable
fun StrengthDayPicker(selected: List<DayOfWeek>, onChange: (List<DayOfWeek>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
            FilterChip(
                selected = day in selected,
                onClick = {
                    onChange(
                        when {
                            day in selected -> selected - day
                            selected.size >= 2 -> selected.drop(1) + day
                            else -> selected + day
                        },
                    )
                },
                label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) },
            )
        }
    }
}

/** Asks for the notification permission when switched on. Stays off if I say no. */
@Composable
fun ReminderSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        onChange(granted)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Next-day reminder", Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = { on ->
                val needsAsk = on && Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                if (needsAsk) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else {
                    denied = false
                    onChange(on)
                }
            },
            modifier = Modifier.semantics { contentDescription = "Next-day reminder" },
        )
    }
    if (denied) Body(NOTIFICATIONS_OFF)
}
