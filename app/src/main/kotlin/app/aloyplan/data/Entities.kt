package app.aloyplan.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.aloyplan.rules.ChangeKind
import app.aloyplan.rules.Energy
import app.aloyplan.rules.ExerciseId
import app.aloyplan.rules.LightenChoice
import app.aloyplan.rules.NextDay
import app.aloyplan.rules.Plan
import app.aloyplan.rules.Reserve
import app.aloyplan.rules.SessionStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

enum class RowType { BAND, DUMBBELL }

/** [date] is the day the session started and never changes, even if it runs past midnight. */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val startedAt: LocalDateTime,
    val energy: Energy,
    val lightenChoice: LightenChoice,
    val status: SessionStatus,
    val warmUpDone: Boolean = false,
    val nextDay: NextDay? = null,
    val nextDayNote: String = "",
    val balanceSupport: String? = null,
)

/** One planned exercise of a session, with the targets the session started with. */
@Entity(
    tableName = "exercise_logs",
    foreignKeys = [ForeignKey(SessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")],
)
data class ExerciseLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exercise: ExerciseId,
    val position: Int,
    val rung: Int,
    val rungLabel: String?,
    val extraText: String?,
    val plannedSets: Int,
    val target: Int,
    val reserve: Reserve?,
    val stopped: Boolean,
)

@Entity(
    tableName = "set_logs",
    foreignKeys = [ForeignKey(ExerciseLogEntity::class, ["id"], ["exerciseLogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("exerciseLogId")],
)
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseLogId: Long,
    val setNumber: Int,
    val reps: Int,
)

@Entity(
    tableName = "balance_logs",
    foreignKeys = [ForeignKey(SessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")],
)
data class BalanceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val position: Int,
    val seconds: Int,
    val targetSeconds: Int,
)

@Entity(tableName = "walks")
data class WalkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val minutes: Int,
)

@Entity(tableName = "exercise_states")
data class ExerciseStateEntity(
    @PrimaryKey val exercise: ExerciseId,
    val rung: Int,
    val rungLabel: String?,
    val sets: Int,
    val target: Int,
)

/** Single row, id 0. Missing row means first start; the defaults below apply. */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 0,
    val rowType: RowType? = null,
    val strengthDay1: DayOfWeek = DayOfWeek.WEDNESDAY,
    val strengthDay2: DayOfWeek = DayOfWeek.SATURDAY,
    val reminderOn: Boolean = false,
    val reminderMinuteOfDay: Int = 600,
    val restSeconds: Int = 90,
    val walkMinutes: Int = Plan.WALK_START,
    val balanceSeconds: Int = Plan.BALANCE_START,
    val onboarded: Boolean = false,
    val doctorNoteDismissedOn: LocalDate? = null,
)

@Entity(tableName = "applied_changes")
data class AppliedChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val basedOnSession: LocalDate?,
    val kind: ChangeKind,
    val exercise: ExerciseId?,
    val beforeRung: Int?,
    val beforeLabel: String?,
    val beforeSets: Int?,
    val beforeTarget: Int?,
)

@Entity(tableName = "declined")
data class DeclinedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val date: LocalDate,
)

data class ExerciseLogFull(
    @Embedded val log: ExerciseLogEntity,
    @Relation(parentColumn = "id", entityColumn = "exerciseLogId") val sets: List<SetLogEntity>,
)

data class SessionFull(
    @Embedded val session: SessionEntity,
    @Relation(entity = ExerciseLogEntity::class, parentColumn = "id", entityColumn = "sessionId")
    val exercises: List<ExerciseLogFull>,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val balance: List<BalanceLogEntity>,
)
