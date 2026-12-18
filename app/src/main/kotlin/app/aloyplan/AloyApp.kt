package app.aloyplan

import android.app.Application
import app.aloyplan.data.AloyDatabase
import app.aloyplan.data.PlanRepository
import app.aloyplan.data.ReminderScheduler
import app.aloyplan.reminder.NextDayReminder
import java.time.Clock

class AloyApp : Application() {
    /** Tests replace these before the first screen is shown. */
    var clock: Clock = Clock.systemDefaultZone()
    val database: AloyDatabase by lazy { databaseFactory() }
    var reminder: ReminderScheduler? = null
    val repository: PlanRepository by lazy { PlanRepository(database, clock, reminder ?: NextDayReminder(this, clock)) }
    var databaseFactory: () -> AloyDatabase = { AloyDatabase.open(this) }
}
