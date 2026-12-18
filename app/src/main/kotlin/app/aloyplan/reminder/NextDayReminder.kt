package app.aloyplan.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.aloyplan.AloyApp
import app.aloyplan.MainActivity
import app.aloyplan.R
import app.aloyplan.data.ReminderScheduler
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Milliseconds from [now] until the day after the session at [minuteOfDay]. Never below 0. */
fun reminderDelayMillis(now: LocalDateTime, sessionDate: LocalDate, minuteOfDay: Int): Long {
    val due = sessionDate.plusDays(1).atStartOfDay().plusMinutes(minuteOfDay.toLong())
    return Duration.between(now, due).toMillis().coerceAtLeast(0)
}

private const val WORK_NAME = "next-day"
private const val CHANNEL = "next_day"
private const val NOTIFICATION_ID = 1

/** One silent notification the day after a session. It only ever asks how I am; it never tells me to train. */
class NextDayReminder(private val context: Context, private val clock: Clock) : ReminderScheduler {
    override fun schedule(sessionDate: LocalDate, minuteOfDay: Int) {
        val delay = reminderDelayMillis(LocalDateTime.now(clock), sessionDate, minuteOfDay)
        val request = OneTimeWorkRequestBuilder<NextDayWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }
}

class NextDayWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as AloyApp
        if (app.repository.pendingNextDay() != null) post(applicationContext)
        return Result.success()
    }

    private fun post(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Next-day question", NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Calisthenicsaurus")
            .setContentText("How are you today after training?")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }
}
