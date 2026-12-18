package app.aloyplan.data

import androidx.room.withTransaction
import app.aloyplan.rules.Declined
import app.aloyplan.rules.Energy
import app.aloyplan.rules.ExerciseId
import app.aloyplan.rules.ExerciseState
import app.aloyplan.rules.HistoryRow
import app.aloyplan.rules.LightenChoice
import app.aloyplan.rules.LoggedExercise
import app.aloyplan.rules.NextDay
import app.aloyplan.rules.PlanState
import app.aloyplan.rules.PlannedExercise
import app.aloyplan.rules.Reserve
import app.aloyplan.rules.RulesInput
import app.aloyplan.rules.SessionStatus
import app.aloyplan.rules.Suggestion
import app.aloyplan.rules.WalkRecord
import app.aloyplan.rules.applySuggestion
import app.aloyplan.rules.clampState
import app.aloyplan.rules.nextDayDue
import app.aloyplan.rules.plannedSession
import app.aloyplan.rules.validateWalk
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class Settings(
    val rowType: RowType?,
    val strengthDays: Set<DayOfWeek>,
    val reminderOn: Boolean,
    val reminderMinuteOfDay: Int,
    val restSeconds: Int,
    val onboarded: Boolean,
)

data class OpenSession(
    val id: Long,
    val status: SessionStatus,
    val planned: List<PlannedExercise>,
    val logged: List<LoggedExercise>,
    val warmUpDone: Boolean,
    val balanceLogged: Int,
)

data class SessionRef(val id: Long, val date: LocalDate)

/** Plans the one notification that asks the next-day question. */
interface ReminderScheduler {
    fun schedule(sessionDate: LocalDate, minuteOfDay: Int)
    fun cancel()

    object None : ReminderScheduler {
        override fun schedule(sessionDate: LocalDate, minuteOfDay: Int) = Unit
        override fun cancel() = Unit
    }
}

/** Everything the screens show, read in one go so they never see half an update. */
data class Snapshot(
    val today: LocalDate,
    val settings: Settings,
    val state: PlanState,
    val sessions: List<SessionFull>,
    val walks: List<WalkRecord>,
    val rulesInput: RulesInput,
)

/**
 * The only way the app reads or writes stored data. It decides no training rule itself;
 * it hands [rulesInput] to the rules module and stores what comes back.
 */
class PlanRepository(
    private val db: AloyDatabase,
    private val clock: Clock,
    private val reminder: ReminderScheduler = ReminderScheduler.None,
) {
    private val dao = db.dao()

    fun today(): LocalDate = LocalDate.now(clock)
    fun now(): LocalDateTime = LocalDateTime.now(clock)

    val snapshot: Flow<Snapshot> = combine(
        combine(dao.observeSessions(), dao.observeWalks(), dao.observeStates(), ::Triple),
        combine(dao.observeSettings(), dao.observeApplied(), dao.observeDeclined(), ::Triple),
    ) { (sessions, walks, states), (settingsRow, applied, declined) ->
        val row = settingsRow ?: SettingsEntity()
        val state = planStateOf(states, row)
        val walkRecords = walks.map { WalkRecord(it.date, it.minutes) }
        Snapshot(
            today = today(),
            settings = row.toSettings(),
            state = state,
            sessions = sessions,
            walks = walkRecords,
            rulesInput = RulesInput(
                today(), sessions.map { it.toRecord() }, state, walkRecords,
                applied.map { it.toChange() }, declined.map { Declined(it.key, it.date) }, row.doctorNoteDismissedOn,
            ),
        )
    }

    val settings: Flow<Settings> = dao.observeSettings().map { (it ?: SettingsEntity()).toSettings() }

    val planState: Flow<PlanState> =
        combine(dao.observeStates(), dao.observeSettings()) { states, row -> planStateOf(states, row ?: SettingsEntity()) }

    /** Newest first. */
    val history: Flow<List<HistoryRow>> = dao.observeSessions().map { all -> all.reversed().map { it.toHistoryRow() } }

    /** Walks of the last seven days including today. */
    val walksThisWeek: Flow<List<WalkRecord>> = dao.observeWalks().map { all ->
        val from = today().minusDays(6)
        all.filter { !it.date.isBefore(from) }.map { WalkRecord(it.date, it.minutes) }
    }

    private suspend fun settingsRow(): SettingsEntity = dao.settings() ?: SettingsEntity()
    private suspend fun currentState(): PlanState = planStateOf(dao.states(), settingsRow())

    suspend fun saveSettings(s: Settings) {
        val wasOn = settingsRow().reminderOn
        storeSettings(s)
        if (wasOn && !s.reminderOn) reminder.cancel()
    }

    private suspend fun storeSettings(s: Settings) = db.withTransaction {
        val days = s.strengthDays.sorted()
        dao.upsertSettings(
            settingsRow().copy(
                rowType = s.rowType,
                strengthDay1 = days.first(),
                strengthDay2 = days.last(),
                reminderOn = s.reminderOn,
                reminderMinuteOfDay = s.reminderMinuteOfDay,
                restSeconds = s.restSeconds,
                onboarded = s.onboarded,
            ),
        )
    }

    suspend fun setExerciseState(s: ExerciseState) = dao.upsertState(clampState(s).toEntity())

    suspend fun setWalkMinutes(minutes: Int) = db.withTransaction {
        dao.upsertSettings(settingsRow().copy(walkMinutes = minutes.coerceIn(5, 120)))
    }

    suspend fun rulesInput(): RulesInput {
        val row = settingsRow()
        return RulesInput(
            today(),
            dao.sessions().map { it.toRecord() },
            planStateOf(dao.states(), row),
            dao.walks().map { WalkRecord(it.date, it.minutes) },
            dao.applied().map { it.toChange() },
            dao.declined().map { Declined(it.key, it.date) },
            row.doctorNoteDismissedOn,
        )
    }

    /** Applies a suggestion I accepted and records what it replaced, so a later crash can take it back. */
    suspend fun accept(s: Suggestion, customLabel: String? = null) = db.withTransaction {
        val before = currentState()
        val basedOn = dao.sessions().lastOrNull { it.session.status != SessionStatus.SKIPPED }?.session?.date
        val result = applySuggestion(before, s, today(), basedOn, customLabel)
        for ((id, state) in result.state.exercises) {
            if (before.exercises[id] != state) dao.upsertState(state.toEntity())
        }
        if (result.state.walkMinutes != before.walkMinutes || result.state.balanceSeconds != before.balanceSeconds) {
            dao.upsertSettings(
                settingsRow().copy(walkMinutes = result.state.walkMinutes, balanceSeconds = result.state.balanceSeconds),
            )
        }
        if (result.changes.isNotEmpty()) dao.insertApplied(result.changes.map { it.toEntity() })
    }

    suspend fun decline(s: Suggestion) = dao.insertDeclined(DeclinedEntity(key = s.key, date = today()))

    suspend fun dismissDoctorNote() = db.withTransaction {
        dao.upsertSettings(settingsRow().copy(doctorNoteDismissedOn = today()))
    }

    /**
     * Stores the targets the session starts with, so later changes to the plan state do not alter this session.
     * If I already have an unfinished session today, that one is returned instead of a second one.
     */
    suspend fun startSession(energy: Energy, choice: LightenChoice): Long = db.withTransaction {
        openSession()?.let { return@withTransaction it.id }
        val id = dao.insertSession(
            SessionEntity(
                date = today(), startedAt = now(), energy = energy, lightenChoice = choice,
                status = SessionStatus.INCOMPLETE,
            ),
        )
        dao.insertExerciseLogs(
            plannedSession(currentState(), choice).mapIndexed { index, p ->
                ExerciseLogEntity(
                    sessionId = id, exercise = p.id, position = index, rung = p.rung, rungLabel = p.rungLabel,
                    extraText = null, plannedSets = p.sets, target = p.target, reserve = null, stopped = false,
                )
            },
        )
        id
    }

    suspend fun skipSession() {
        dao.insertSession(
            SessionEntity(
                date = today(), startedAt = now(), energy = Energy.EXHAUSTED,
                lightenChoice = LightenChoice.AS_PLANNED, status = SessionStatus.SKIPPED,
            ),
        )
    }

    /** The unfinished session I started today, if there is one. Unfinished sessions of earlier days stay closed. */
    suspend fun openSession(): OpenSession? =
        dao.sessions()
            .lastOrNull { it.session.status == SessionStatus.INCOMPLETE && it.session.date == today() }
            ?.toOpenSession()

    /** A session I am in the middle of, whatever the date: one that runs past midnight stays the same session. */
    suspend fun sessionById(id: Long): OpenSession? = dao.sessionFull(id)?.toOpenSession()

    /** Removes a session I left before doing anything in it, so it never counts as unfinished. */
    suspend fun discardIfEmpty(sessionId: Long) = db.withTransaction {
        val full = dao.sessionFull(sessionId) ?: return@withTransaction
        val untouched = full.session.status == SessionStatus.INCOMPLETE && full.balance.isEmpty() &&
            full.exercises.all { it.sets.isEmpty() && !it.log.stopped }
        if (untouched) dao.deleteSession(sessionId)
    }

    suspend fun markWarmUpDone(sessionId: Long) = updateSession(sessionId) { it.copy(warmUpDone = true) }

    suspend fun logSet(sessionId: Long, id: ExerciseId, setNumber: Int, reps: Int, extraText: String?) =
        db.withTransaction {
            val log = dao.exerciseLog(sessionId, id) ?: return@withTransaction
            dao.deleteSet(log.id, setNumber)
            dao.insertSet(SetLogEntity(exerciseLogId = log.id, setNumber = setNumber, reps = reps.coerceAtLeast(0)))
            val text = extraText?.trim()?.takeIf { it.isNotEmpty() }
            if (text != null && text != log.extraText) dao.updateExerciseLog(log.copy(extraText = text))
        }

    suspend fun lastExtraText(id: ExerciseId): String? = dao.lastExtraText(id)

    suspend fun logReserve(sessionId: Long, id: ExerciseId, reserve: Reserve) = db.withTransaction {
        dao.exerciseLog(sessionId, id)?.let { dao.updateExerciseLog(it.copy(reserve = reserve)) }
    }

    suspend fun stopExercise(sessionId: Long, id: ExerciseId) = db.withTransaction {
        dao.exerciseLog(sessionId, id)?.let { dao.updateExerciseLog(it.copy(stopped = true)) }
    }

    suspend fun logBalance(sessionId: Long, seconds: Int, support: String) = db.withTransaction {
        dao.insertBalance(
            BalanceLogEntity(
                sessionId = sessionId, position = dao.balanceCount(sessionId), seconds = seconds.coerceAtLeast(0),
                targetSeconds = settingsRow().balanceSeconds,
            ),
        )
        updateSession(sessionId) { it.copy(balanceSupport = support) }
    }

    suspend fun finishSession(sessionId: Long) {
        updateSession(sessionId) {
            val status =
                if (it.lightenChoice == LightenChoice.AS_PLANNED) SessionStatus.COMPLETE else SessionStatus.LIGHTENED
            it.copy(status = status)
        }
        val row = settingsRow()
        val session = dao.session(sessionId)
        if (row.reminderOn && session != null) reminder.schedule(session.date, row.reminderMinuteOfDay)
    }

    /** The latest session I trained in, if its next-day question is due and unanswered. */
    suspend fun pendingNextDay(): SessionRef? {
        val last = dao.sessions().lastOrNull { it.session.status != SessionStatus.SKIPPED }?.session ?: return null
        return if (last.nextDay == null && nextDayDue(last.date, today())) SessionRef(last.id, last.date) else null
    }

    suspend fun saveNextDay(sessionId: Long, answer: NextDay, note: String) {
        updateSession(sessionId) { it.copy(nextDay = answer, nextDayNote = note.trim()) }
        if (settingsRow().reminderOn) reminder.cancel()
    }

    suspend fun logWalk(date: LocalDate, minutes: Int): Boolean {
        if (!validateWalk(date, minutes, today())) return false
        dao.insertWalk(WalkEntity(date = date, minutes = minutes))
        return true
    }

    suspend fun lastSessionStart(): LocalDateTime? =
        dao.sessions().lastOrNull { it.session.status != SessionStatus.SKIPPED }?.session?.startedAt

    private suspend fun updateSession(id: Long, change: (SessionEntity) -> SessionEntity) = db.withTransaction {
        dao.session(id)?.let { dao.updateSession(change(it)) }
    }
}
