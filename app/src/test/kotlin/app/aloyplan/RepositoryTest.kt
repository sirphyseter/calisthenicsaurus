package app.aloyplan

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.aloyplan.data.AloyDatabase
import app.aloyplan.data.PlanRepository
import app.aloyplan.data.RowType
import app.aloyplan.rules.ChangeKind
import app.aloyplan.rules.Energy
import app.aloyplan.rules.ExerciseId
import app.aloyplan.rules.LightenChoice
import app.aloyplan.rules.NextDay
import app.aloyplan.rules.Plan
import app.aloyplan.rules.Reserve
import app.aloyplan.rules.SessionStatus
import app.aloyplan.rules.Suggestion
import app.aloyplan.rules.plannedSession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RepositoryTest {
    private lateinit var db: AloyDatabase
    private lateinit var repo: PlanRepository
    private val clock = TestClock(LocalDateTime.of(2027, 1, 6, 18, 0))
    private val today: LocalDate get() = clock.now.toLocalDate()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AloyDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PlanRepository(db, clock)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun runFullSession(choice: LightenChoice = LightenChoice.AS_PLANNED, energy: Energy = Energy.GOOD): Long {
        val id = repo.startSession(energy, choice)
        repo.markWarmUpDone(id)
        for (p in plannedSession(repo.planState.first(), choice)) {
            for (n in 1..p.sets) repo.logSet(id, p.id, n, p.target, if (p.id == ExerciseId.ROW) "red band" else null)
            repo.logReserve(id, p.id, Reserve.YES)
        }
        repeat(4) { repo.logBalance(id, 15, "Fingertips") }
        repo.finishSession(id)
        return id
    }

    @Test
    fun firstOpen_defaults() = runBlocking {
        val s = repo.settings.first()
        assertNull(s.rowType)
        assertEquals(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY), s.strengthDays)
        assertFalse(s.reminderOn)
        assertEquals(600, s.reminderMinuteOfDay)
        assertEquals(90, s.restSeconds)
        assertFalse(s.onboarded)
        assertEquals(Plan.initialState(), repo.planState.first())
    }

    @Test
    fun saveSettings_roundTrip() = runBlocking {
        val s = repo.settings.first().copy(rowType = RowType.BAND, onboarded = true, restSeconds = 120)
        repo.saveSettings(s)
        assertEquals(s, repo.settings.first())
    }

    @Test
    fun sessionRoundTrip() = runBlocking {
        val id = runFullSession()
        clock.now = clock.now.plusDays(1)
        repo.saveNextDay(id, NextDay.AS_USUAL, "")
        val record = repo.rulesInput().sessions.single()
        assertEquals(SessionStatus.COMPLETE, record.status)
        assertEquals(NextDay.AS_USUAL, record.nextDay)
        assertEquals(listOf(listOf(8), listOf(8), listOf(10), listOf(10), listOf(5)), record.results.map { it.reps })
        assertTrue(record.results.all { it.reserve == Reserve.YES })
        assertEquals(listOf(15, 15, 15, 15), record.balance!!.seconds)
        assertEquals("red band", repo.lastExtraText(ExerciseId.ROW))
    }

    @Test
    fun sessionKeepsStartDate() = runBlocking {
        clock.now = LocalDateTime.of(2027, 1, 6, 23, 50)
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        clock.now = LocalDateTime.of(2027, 1, 7, 0, 20)
        repo.finishSession(id)
        assertEquals(LocalDate.of(2027, 1, 6), repo.rulesInput().sessions.single().date)
        val pending = repo.pendingNextDay()!!
        assertEquals(id, pending.id)
        assertEquals(LocalDate.of(2027, 1, 6), pending.date)
    }

    @Test
    fun sessionById_stillOpenAfterMidnight() = runBlocking {
        clock.now = LocalDateTime.of(2027, 1, 6, 23, 50)
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        clock.now = LocalDateTime.of(2027, 1, 7, 0, 20)
        repo.logSet(id, ExerciseId.CHAIR_SQUAT, 1, 8, null)
        val open = repo.sessionById(id)!!
        assertEquals(SessionStatus.INCOMPLETE, open.status)
        assertEquals(listOf(8), open.logged.first { it.id == ExerciseId.CHAIR_SQUAT }.reps)
    }

    @Test
    fun startSession_twiceReturnsSameSession() = runBlocking {
        val first = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        val second = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        assertEquals(first, second)
        assertEquals(1, repo.rulesInput().sessions.size)
    }

    @Test
    fun discardIfEmpty_removesUntouchedSession() = runBlocking {
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.markWarmUpDone(id)
        repo.discardIfEmpty(id)
        assertTrue(repo.rulesInput().sessions.isEmpty())
        assertNull(repo.lastSessionStart())
    }

    @Test
    fun discardIfEmpty_keepsSessionWithWork() = runBlocking {
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.logSet(id, ExerciseId.CHAIR_SQUAT, 1, 8, null)
        repo.discardIfEmpty(id)
        assertEquals(1, repo.rulesInput().sessions.size)
    }

    @Test
    fun discardIfEmpty_keepsStoppedExercise() = runBlocking {
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.stopExercise(id, ExerciseId.CHAIR_SQUAT)
        repo.discardIfEmpty(id)
        assertEquals(1, repo.rulesInput().sessions.size)
    }

    @Test
    fun pendingNextDay_notOnSessionDay() = runBlocking {
        runFullSession()
        assertNull(repo.pendingNextDay())
    }

    @Test
    fun pendingNextDay_goneAfterAnswer() = runBlocking {
        val id = runFullSession()
        clock.now = clock.now.plusDays(1)
        repo.saveNextDay(id, NextDay.CRASH, "flat all day")
        assertNull(repo.pendingNextDay())
    }

    @Test
    fun openSession_resumesSameDay() = runBlocking {
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.markWarmUpDone(id)
        repo.logSet(id, ExerciseId.CHAIR_SQUAT, 1, 7, null)
        val open = repo.openSession()!!
        assertEquals(id, open.id)
        assertTrue(open.warmUpDone)
        assertEquals(listOf(7), open.logged.first { it.id == ExerciseId.CHAIR_SQUAT }.reps)
    }

    @Test
    fun openSession_onlySameDay() = runBlocking {
        repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        clock.now = clock.now.plusDays(1)
        assertNull(repo.openSession())
    }

    @Test
    fun logSet_twiceForSameSetKeepsLatest() = runBlocking {
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.logSet(id, ExerciseId.CHAIR_SQUAT, 1, 7, null)
        repo.logSet(id, ExerciseId.CHAIR_SQUAT, 1, 8, null)
        assertEquals(listOf(8), repo.openSession()!!.logged.first { it.id == ExerciseId.CHAIR_SQUAT }.reps)
    }

    @Test
    fun lightenedStatus() = runBlocking {
        repo.setExerciseState(Plan.initialState().exercises.getValue(ExerciseId.CHAIR_SQUAT).copy(sets = 2))
        runFullSession(LightenChoice.ONE_SET, Energy.TIRED)
        val record = repo.rulesInput().sessions.single()
        assertEquals(SessionStatus.LIGHTENED, record.status)
        assertTrue(record.results.all { it.sets == 1 })
    }

    @Test
    fun skipSession_storedAsSkipped() = runBlocking {
        repo.skipSession()
        val record = repo.rulesInput().sessions.single()
        assertEquals(SessionStatus.SKIPPED, record.status)
        assertNull(repo.lastSessionStart())
        assertNull(repo.openSession())
    }

    @Test
    fun acceptStoresChange() = runBlocking {
        runFullSession()
        clock.now = clock.now.plusDays(1)
        repo.accept(Suggestion.OneMoreRep(ExerciseId.CHAIR_SQUAT, 9, "r"))
        assertEquals(9, repo.planState.first().exercises.getValue(ExerciseId.CHAIR_SQUAT).target)
        val change = repo.rulesInput().applied.single()
        assertEquals(ChangeKind.REP, change.kind)
        assertEquals(8, change.before!!.target)
        assertEquals(today, change.date)
        assertEquals(today.minusDays(1), change.basedOnSession)
    }

    @Test
    fun acceptWalkAndBalance() = runBlocking {
        repo.accept(Suggestion.LongerWalk(20, "r"))
        repo.accept(Suggestion.LongerBalance(20, "r"))
        val state = repo.planState.first()
        assertEquals(20, state.walkMinutes)
        assertEquals(20, state.balanceSeconds)
        assertEquals(listOf(ChangeKind.WALK, ChangeKind.BALANCE), repo.rulesInput().applied.map { it.kind })
    }

    @Test
    fun declineStored() = runBlocking {
        repo.decline(Suggestion.OneMoreRep(ExerciseId.CHAIR_SQUAT, 9, "r"))
        val d = repo.rulesInput().declined.single()
        assertEquals("rep:CHAIR_SQUAT", d.key)
        assertEquals(today, d.date)
    }

    @Test
    fun dismissDoctorNote_storesToday() = runBlocking {
        repo.dismissDoctorNote()
        assertEquals(today, repo.rulesInput().doctorNoteDismissedOn)
    }

    @Test
    fun walkRejected() = runBlocking {
        assertFalse(repo.logWalk(today, 0))
        assertFalse(repo.logWalk(today.plusDays(1), 15))
        assertTrue(repo.rulesInput().walks.isEmpty())
    }

    @Test
    fun walkStored() = runBlocking {
        assertTrue(repo.logWalk(today.minusDays(2), 20))
        assertEquals(20, repo.rulesInput().walks.single().minutes)
    }

    @Test
    fun setExerciseState_clamped() = runBlocking {
        repo.setExerciseState(Plan.initialState().exercises.getValue(ExerciseId.CHAIR_SQUAT).copy(target = 40))
        assertEquals(10, repo.planState.first().exercises.getValue(ExerciseId.CHAIR_SQUAT).target)
    }

    @Test
    fun history_newestFirst() = runBlocking {
        runFullSession()
        clock.now = clock.now.plusDays(3)
        repo.skipSession()
        val rows = repo.history.first()
        assertEquals(listOf(SessionStatus.SKIPPED, SessionStatus.COMPLETE), rows.map { it.status })
        assertEquals("10 (standard; red band)", rows[1].cells[ExerciseId.ROW])
    }
}

@RunWith(RobolectricTestRunner::class)
class RepositoryReminderTest {
    private class Recorder : app.aloyplan.data.ReminderScheduler {
        val calls = mutableListOf<String>()
        override fun schedule(sessionDate: LocalDate, minuteOfDay: Int) { calls += "schedule $sessionDate $minuteOfDay" }
        override fun cancel() { calls += "cancel" }
    }

    private val clock = TestClock(LocalDateTime.of(2027, 1, 6, 18, 0))
    private val recorder = Recorder()
    private lateinit var db: AloyDatabase
    private lateinit var repo: PlanRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AloyDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PlanRepository(db, clock, recorder)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun reminderOff_nothingScheduled() = runBlocking {
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.finishSession(id)
        assertTrue(recorder.calls.isEmpty())
    }

    @Test
    fun reminderOn_scheduledForSessionDate() = runBlocking {
        repo.saveSettings(repo.settings.first().copy(reminderOn = true, reminderMinuteOfDay = 540))
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.finishSession(id)
        assertEquals(listOf("schedule 2027-01-06 540"), recorder.calls)
    }

    @Test
    fun answer_cancelsReminder() = runBlocking {
        repo.saveSettings(repo.settings.first().copy(reminderOn = true))
        val id = repo.startSession(Energy.GOOD, LightenChoice.AS_PLANNED)
        repo.finishSession(id)
        repo.saveNextDay(id, NextDay.AS_USUAL, "")
        assertEquals("cancel", recorder.calls.last())
    }

    @Test
    fun switchingOff_cancelsReminder() = runBlocking {
        repo.saveSettings(repo.settings.first().copy(reminderOn = true))
        repo.saveSettings(repo.settings.first().copy(reminderOn = false))
        assertEquals(listOf("cancel"), recorder.calls)
    }
}
