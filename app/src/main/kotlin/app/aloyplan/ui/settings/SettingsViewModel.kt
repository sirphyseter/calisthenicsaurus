package app.aloyplan.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aloyplan.data.PlanRepository
import app.aloyplan.data.Settings
import app.aloyplan.rules.ExerciseState
import app.aloyplan.rules.PlanState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUi(val settings: Settings, val state: PlanState)

class SettingsViewModel(private val repo: PlanRepository) : ViewModel() {
    val ui: StateFlow<SettingsUi?> = repo.snapshot.map { SettingsUi(it.settings, it.state) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(settings: Settings) {
        viewModelScope.launch { repo.saveSettings(settings) }
    }

    fun setExercise(state: ExerciseState) {
        viewModelScope.launch { repo.setExerciseState(state) }
    }

    fun setWalkMinutes(minutes: Int) {
        viewModelScope.launch { repo.setWalkMinutes(minutes) }
    }
}
