package app.aloyplan.rules

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

enum class TodayKind { STRENGTH, WALK_OFFER, NOTHING }

/** 1-based plan week in 7-day blocks from the first session. 0 before the first session. */
fun planWeek(firstSession: LocalDate?, today: LocalDate): Int {
    if (firstSession == null || today.isBefore(firstSession)) return 0
    return (ChronoUnit.DAYS.between(firstSession, today) / 7).toInt() + 1
}

fun todayKind(today: LocalDate, strengthDays: Set<DayOfWeek>, sessionToday: Boolean, walkToday: Boolean): TodayKind =
    when {
        today.dayOfWeek in strengthDays && !sessionToday -> TodayKind.STRENGTH
        !walkToday -> TodayKind.WALK_OFFER
        else -> TodayKind.NOTHING
    }

fun isWithin48h(lastSessionStart: LocalDateTime?, now: LocalDateTime): Boolean =
    lastSessionStart != null && Duration.between(lastSessionStart, now) < Duration.ofHours(48)

/** The next-day question belongs to the day after the session started, however long the session ran. */
fun nextDayDue(sessionDate: LocalDate, today: LocalDate): Boolean = today.isAfter(sessionDate)

fun estimatedMinutes(state: PlanState): Int = if (state.exercises.values.all { it.sets == 1 }) 20 else 30
