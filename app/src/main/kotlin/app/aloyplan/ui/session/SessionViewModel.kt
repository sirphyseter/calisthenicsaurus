package app.aloyplan.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aloyplan.content.ExerciseText
import app.aloyplan.content.PlanContent
import app.aloyplan.data.OpenSession
import app.aloyplan.data.PlanRepository
import app.aloyplan.data.RowType
import app.aloyplan.data.SessionRef
import app.aloyplan.rules.Energy
import app.aloyplan.rules.ExerciseId
import app.aloyplan.rules.LightenChoice
import app.aloyplan.rules.NextDay
import app.aloyplan.rules.Plan
import app.aloyplan.rules.Reserve
import app.aloyplan.rules.SessionStatus
import app.aloyplan.rules.SessionStep
import app.aloyplan.rules.resumePoint
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface SessionUi {
    data object Loading : SessionUi
    data class EnergyCheck(val pendingNextDay: SessionRef?) : SessionUi
    data object TiredChoice : SessionUi
    data object ExhaustedChoice : SessionUi
    data object WarmUp : SessionUi
    data class Exercise(
        val index: Int,
        val count: Int,
        val id: ExerciseId,
        val name: String,
        val variant: String,
        val target: Int,
        val setNumber: Int,
        val sets: Int,
        val perSide: Boolean,
        val text: ExerciseText,
        val extraLabel: String?,
        val extraPreset: String,
    ) : SessionUi
    data class ReserveQuestion(val name: String) : SessionUi
    data class StopNote(val name: String) : SessionUi
    data class Rest(val endsAtMillis: Long) : SessionUi
    data class Balance(val round: Int, val leftSide: Boolean, val targetSeconds: Int) : SessionUi
    data class Summary(val lines: List<String>) : SessionUi
    data object Closed : SessionUi
}

private const val REST_ENDS_AT = "restEndsAt"

/**
 * Walks me through one session. The position always comes from what is stored
 * (see resumePoint), so the session survives the app being closed. Once I am in a session
 * it is followed by its id, so it stays the same session past midnight.
 */
class SessionViewModel(
    private val repo: PlanRepository,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val _ui = MutableStateFlow<SessionUi>(SessionUi.Loading)
    val ui: StateFlow<SessionUi> = _ui

    private var open: OpenSession? = null
    private var sessionId: Long? = null
    private var asksToStop = false
    private var nextDayHandled = false

    fun nowMillis(): Long = clock.millis()

    init {
        viewModelScope.launch {
            sessionId = repo.openSession()?.id
            if (sessionId == null) showEnergyCheck() else show()
        }
    }

    private suspend fun showEnergyCheck() {
        _ui.value = SessionUi.EnergyCheck(if (nextDayHandled) null else repo.pendingNextDay())
    }

    fun answerNextDay(ref: SessionRef, answer: NextDay, note: String) = viewModelScope.launch {
        repo.saveNextDay(ref.id, answer, note)
        nextDayHandled = true
        showEnergyCheck()
    }

    fun skipNextDay() = viewModelScope.launch {
        nextDayHandled = true
        showEnergyCheck()
    }

    fun energy(energy: Energy) {
        when (energy) {
            Energy.GOOD -> start(Energy.GOOD, LightenChoice.AS_PLANNED)
            Energy.TIRED -> _ui.value = SessionUi.TiredChoice
            Energy.EXHAUSTED -> _ui.value = SessionUi.ExhaustedChoice
        }
    }

    fun start(energy: Energy, choice: LightenChoice) = viewModelScope.launch {
        sessionId = repo.startSession(energy, choice)
        show()
    }

    fun skipToday() = viewModelScope.launch {
        repo.skipSession()
        _ui.value = SessionUi.Closed
    }

    fun warmUpDone() = act { repo.markWarmUpDone(it.id) }

    fun setDone(reps: Int, extraText: String?) = act { session ->
        val step = currentStep(session) as? SessionStep.ExerciseSet ?: return@act
        val planned = session.planned[step.index]
        repo.logSet(session.id, planned.id, step.setNumber, reps, extraText)
        if (step.setNumber < planned.sets) startRest()
    }

    fun reserve(reserve: Reserve) = act { session ->
        val step = currentStep(session) as? SessionStep.ReserveQuestion ?: return@act
        repo.logReserve(session.id, session.planned[step.index].id, reserve)
        if (step.index < session.planned.lastIndex) startRest()
    }

    fun askToStop() = act { asksToStop = true }

    fun keepGoing() = act { asksToStop = false }

    fun stopExercise(endSession: Boolean) = viewModelScope.launch {
        val session = open ?: return@launch
        (currentStep(session) as? SessionStep.ExerciseSet)?.let { repo.stopExercise(session.id, session.planned[it.index].id) }
        asksToStop = false
        saved[REST_ENDS_AT] = null
        if (endSession) _ui.value = SessionUi.Closed else show()
    }

    fun restOver() = act { saved[REST_ENDS_AT] = null }

    fun extendRest() = act { saved[REST_ENDS_AT] = (saved.get<Long>(REST_ENDS_AT) ?: nowMillis()) + 30_000 }

    fun balanceDone(seconds: Int, support: String) = act { repo.logBalance(it.id, seconds, support) }

    /** Counts the session as done without the one-leg stand. */
    fun finishWithoutBalance() = act { repo.finishSession(it.id) }

    /** Closes the summary. The session was already stored as done when the summary appeared. */
    fun finish() {
        _ui.value = SessionUi.Closed
    }

    /** Leaves the session unfinished. It can be continued today. A session with nothing in it is removed. */
    fun leave() = viewModelScope.launch {
        sessionId?.let { repo.discardIfEmpty(it) }
        _ui.value = SessionUi.Closed
    }

    private suspend fun startRest() {
        saved[REST_ENDS_AT] = nowMillis() + repo.settings.first().restSeconds * 1000L
    }

    private fun act(block: suspend (OpenSession) -> Unit) = viewModelScope.launch {
        open?.let { block(it) }
        show()
    }

    private fun currentStep(session: OpenSession): SessionStep =
        resumePoint(session.planned, session.logged, session.warmUpDone, session.balanceLogged)

    private suspend fun show() {
        var session = sessionId?.let { repo.sessionById(it) }
        if (session != null && session.status == SessionStatus.INCOMPLETE && currentStep(session) == SessionStep.Summary) {
            repo.finishSession(session.id)
            session = repo.sessionById(session.id)
        }
        open = session
        if (session == null) {
            _ui.value = SessionUi.Closed
            return
        }
        if (session.status != SessionStatus.INCOMPLETE) {
            _ui.value = SessionUi.Summary(summary(session))
            return
        }
        val step = currentStep(session)
        val restEndsAt = saved.get<Long>(REST_ENDS_AT)
        val resting = restEndsAt != null && restEndsAt > nowMillis() && step is SessionStep.ExerciseSet
        _ui.value = when {
            asksToStop && step is SessionStep.ExerciseSet ->
                SessionUi.StopNote(Plan.spec(session.planned[step.index].id).name)
            resting -> SessionUi.Rest(restEndsAt!!)
            else -> when (step) {
                SessionStep.WarmUp -> SessionUi.WarmUp
                is SessionStep.ExerciseSet -> exercise(session, step)
                is SessionStep.ReserveQuestion ->
                    SessionUi.ReserveQuestion(Plan.spec(session.planned[step.index].id).name)
                is SessionStep.Balance ->
                    SessionUi.Balance(step.round, step.leftSide, repo.planState.first().balanceSeconds)
                SessionStep.Summary -> SessionUi.Summary(summary(session))
            }
        }
    }

    private suspend fun exercise(session: OpenSession, step: SessionStep.ExerciseSet): SessionUi.Exercise {
        val planned = session.planned[step.index]
        val spec = Plan.spec(planned.id)
        val rowType = repo.settings.first().rowType
        return SessionUi.Exercise(
            index = step.index,
            count = session.planned.size,
            id = planned.id,
            name = spec.name,
            variant = Plan.label(planned.id, planned.rung, planned.rungLabel),
            target = planned.target,
            setNumber = step.setNumber,
            sets = planned.sets,
            perSide = spec.perSide || (planned.id == ExerciseId.ROW && rowType == RowType.DUMBBELL),
            text = PlanContent.exercise(planned.id, rowType),
            extraLabel = when (planned.id) {
                ExerciseId.ROW -> "Band / weight"
                ExerciseId.WALL_PUSH_UP -> "Surface"
                else -> null
            },
            extraPreset = repo.lastExtraText(planned.id).orEmpty(),
        )
    }

    private fun summary(session: OpenSession): List<String> {
        val logged = session.logged.associateBy { it.id }
        return session.planned.map { p ->
            val log = logged[p.id]
            val reps = log?.reps.orEmpty()
            val done = when {
                reps.isEmpty() && log?.stopped == true -> "stopped"
                log?.stopped == true -> reps.joinToString(" / ") + ", stopped"
                else -> reps.joinToString(" / ")
            }
            "${Plan.spec(p.id).name}: $done"
        } + "One-leg stand: ${session.balanceLogged / 2} rounds per side"
    }
}
