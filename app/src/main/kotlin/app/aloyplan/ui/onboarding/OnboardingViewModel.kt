package app.aloyplan.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aloyplan.data.PlanRepository
import app.aloyplan.data.RowType
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OnboardingViewModel(private val repo: PlanRepository) : ViewModel() {
    fun start(rowType: RowType, days: Set<DayOfWeek>, reminderOn: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.saveSettings(
                repo.settings.first().copy(rowType = rowType, strengthDays = days, reminderOn = reminderOn, onboarded = true),
            )
            onDone()
        }
    }
}
