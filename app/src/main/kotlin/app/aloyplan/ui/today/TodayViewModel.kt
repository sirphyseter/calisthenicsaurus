package app.aloyplan.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aloyplan.data.PlanRepository
import app.aloyplan.data.SessionRef
import app.aloyplan.data.Snapshot
import app.aloyplan.rules.NextDay
import app.aloyplan.rules.Plan
import app.aloyplan.rules.SessionStatus
import app.aloyplan.rules.Suggestion
import app.aloyplan.rules.TodayKind
import app.aloyplan.rules.estimatedMinutes
import app.aloyplan.rules.isWithin48h
import app.aloyplan.rules.planWeek
import app.aloyplan.rules.suggest
import app.aloyplan.rules.todayKind
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUi(
    val today: LocalDate,
    val week: Int,
    val kind: TodayKind,
    val exercises: List<String>,
    val minutes: Int,
    val within48h: Boolean,
    val canResume: Boolean,
    val suggestions: List<Suggestion>,
    val pendingNextDay: SessionRef?,
    val walkMinutes: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val repo: PlanRepository) : ViewModel() {
    private val tick = MutableStateFlow(0)

    val ui: StateFlow<TodayUi?> = combine(repo.snapshot, tick) { snapshot, _ -> snapshot }
        .mapLatest(::build)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Called when the screen comes back, so a new day or a finished session shows up. */
    fun refresh() {
        tick.value++
    }

    private suspend fun build(snapshot: Snapshot): TodayUi {
        val today = repo.today()
        val live = snapshot.sessions.filter { it.session.status != SessionStatus.SKIPPED }
        val canResume = repo.openSession() != null
        val closedToday = snapshot.sessions.any {
            it.session.date == today && it.session.status != SessionStatus.INCOMPLETE
        }
        return TodayUi(
            today = today,
            week = planWeek(live.firstOrNull()?.session?.date, today),
            kind = todayKind(today, snapshot.settings.strengthDays, closedToday, snapshot.walks.any { it.date == today }),
            exercises = Plan.exercises.map { spec ->
                val s = snapshot.state.exercises.getValue(spec.id)
                "${spec.name}  ${s.sets} × ${s.target}" + if (spec.perSide) " per side" else ""
            },
            minutes = estimatedMinutes(snapshot.state),
            within48h = !canResume && isWithin48h(repo.lastSessionStart(), repo.now()),
            canResume = canResume,
            suggestions = suggest(snapshot.rulesInput.copy(today = today)),
            pendingNextDay = repo.pendingNextDay(),
            walkMinutes = snapshot.state.walkMinutes,
        )
    }

    fun accept(s: Suggestion, customLabel: String? = null) {
        viewModelScope.launch {
            if (s is Suggestion.DoctorNote) repo.dismissDoctorNote() else repo.accept(s, customLabel)
        }
    }

    fun decline(s: Suggestion) {
        viewModelScope.launch { repo.decline(s) }
    }

    fun saveNextDay(id: Long, answer: NextDay, note: String) {
        viewModelScope.launch { repo.saveNextDay(id, answer, note) }
    }

    fun logWalk(date: LocalDate, minutes: Int) {
        viewModelScope.launch { repo.logWalk(date, minutes) }
    }
}
