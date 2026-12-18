package app.aloyplan.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aloyplan.data.PlanRepository
import app.aloyplan.data.toHistoryRow
import app.aloyplan.rules.HistoryRow
import app.aloyplan.rules.NextDay
import app.aloyplan.rules.SessionStatus
import app.aloyplan.rules.WalkRecord
import app.aloyplan.rules.historyCsv
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [canEditNextDay] is true only for the latest session I trained in. */
data class HistoryItem(val sessionId: Long, val row: HistoryRow, val canEditNextDay: Boolean)

data class HistoryUi(val items: List<HistoryItem>, val walks: List<WalkRecord>, val csv: String)

class HistoryViewModel(private val repo: PlanRepository) : ViewModel() {
    val ui: StateFlow<HistoryUi?> = combine(repo.snapshot, repo.walksThisWeek) { snapshot, walks ->
        val latestTrained = snapshot.sessions.lastOrNull { it.session.status != SessionStatus.SKIPPED }?.session?.id
        val oldestFirst = snapshot.sessions.map { it.toHistoryRow() }
        HistoryUi(
            items = snapshot.sessions.reversed().map {
                HistoryItem(it.session.id, it.toHistoryRow(), it.session.id == latestTrained && it.session.date < snapshot.today)
            },
            walks = walks,
            csv = historyCsv(oldestFirst),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveNextDay(sessionId: Long, answer: NextDay, note: String) {
        viewModelScope.launch { repo.saveNextDay(sessionId, answer, note) }
    }
}
