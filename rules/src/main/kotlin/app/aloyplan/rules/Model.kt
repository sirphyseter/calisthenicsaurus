package app.aloyplan.rules

import java.time.LocalDate

enum class ExerciseId { CHAIR_SQUAT, WALL_PUSH_UP, ROW, GLUTE_BRIDGE, DEAD_BUG }
enum class Energy { GOOD, TIRED, EXHAUSTED }
enum class SessionStatus { COMPLETE, INCOMPLETE, LIGHTENED, SKIPPED }
enum class NextDay { AS_USUAL, MORE_TIRED, CRASH }
enum class Reserve { YES, BARELY }

/** Where one exercise stands right now. [rungLabel] is set only for steps I described myself. */
data class ExerciseState(val id: ExerciseId, val rung: Int, val rungLabel: String?, val sets: Int, val target: Int)

data class PlanState(val exercises: Map<ExerciseId, ExerciseState>, val balanceSeconds: Int, val walkMinutes: Int)

/** What was planned ([rung], [sets], [target]) and what was done ([reps]) for one exercise in one session. */
data class ExerciseResult(
    val id: ExerciseId,
    val rung: Int,
    val sets: Int,
    val target: Int,
    val reps: List<Int>,
    val reserve: Reserve?,
    val stopped: Boolean,
)

data class BalanceResult(val targetSeconds: Int, val seconds: List<Int>)

data class SessionRecord(
    val date: LocalDate,
    val status: SessionStatus,
    val results: List<ExerciseResult>,
    val balance: BalanceResult?,
    val nextDay: NextDay?,
)

data class WalkRecord(val date: LocalDate, val minutes: Int)
