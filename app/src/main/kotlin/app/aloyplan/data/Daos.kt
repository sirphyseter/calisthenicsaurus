package app.aloyplan.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import app.aloyplan.rules.ExerciseId
import kotlinx.coroutines.flow.Flow

@Dao
interface AloyDao {
    @Transaction
    @Query("SELECT * FROM sessions ORDER BY date, id")
    fun observeSessions(): Flow<List<SessionFull>>

    @Transaction
    @Query("SELECT * FROM sessions ORDER BY date, id")
    suspend fun sessions(): List<SessionFull>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun session(id: Long): SessionEntity?

    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun sessionFull(id: Long): SessionFull?

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Update
    suspend fun updateSession(session: SessionEntity)

    @Insert
    suspend fun insertExerciseLogs(logs: List<ExerciseLogEntity>)

    @Update
    suspend fun updateExerciseLog(log: ExerciseLogEntity)

    @Query("SELECT * FROM exercise_logs WHERE sessionId = :sessionId AND exercise = :exercise")
    suspend fun exerciseLog(sessionId: Long, exercise: ExerciseId): ExerciseLogEntity?

    @Query(
        "SELECT extraText FROM exercise_logs WHERE exercise = :exercise AND extraText IS NOT NULL " +
            "AND extraText != '' ORDER BY id DESC LIMIT 1",
    )
    suspend fun lastExtraText(exercise: ExerciseId): String?

    @Query("DELETE FROM set_logs WHERE exerciseLogId = :exerciseLogId AND setNumber = :setNumber")
    suspend fun deleteSet(exerciseLogId: Long, setNumber: Int)

    @Insert
    suspend fun insertSet(set: SetLogEntity)

    @Insert
    suspend fun insertBalance(log: BalanceLogEntity)

    @Query("SELECT COUNT(*) FROM balance_logs WHERE sessionId = :sessionId")
    suspend fun balanceCount(sessionId: Long): Int

    @Query("SELECT * FROM walks ORDER BY date, id")
    fun observeWalks(): Flow<List<WalkEntity>>

    @Query("SELECT * FROM walks ORDER BY date, id")
    suspend fun walks(): List<WalkEntity>

    @Insert
    suspend fun insertWalk(walk: WalkEntity)

    @Query("SELECT * FROM exercise_states")
    fun observeStates(): Flow<List<ExerciseStateEntity>>

    @Query("SELECT * FROM exercise_states")
    suspend fun states(): List<ExerciseStateEntity>

    @Upsert
    suspend fun upsertState(state: ExerciseStateEntity)

    @Query("SELECT * FROM settings WHERE id = 0")
    fun observeSettings(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 0")
    suspend fun settings(): SettingsEntity?

    @Upsert
    suspend fun upsertSettings(settings: SettingsEntity)

    @Query("SELECT * FROM applied_changes ORDER BY id")
    fun observeApplied(): Flow<List<AppliedChangeEntity>>

    @Query("SELECT * FROM applied_changes ORDER BY id")
    suspend fun applied(): List<AppliedChangeEntity>

    @Insert
    suspend fun insertApplied(changes: List<AppliedChangeEntity>)

    @Query("SELECT * FROM declined ORDER BY id")
    fun observeDeclined(): Flow<List<DeclinedEntity>>

    @Query("SELECT * FROM declined ORDER BY id")
    suspend fun declined(): List<DeclinedEntity>

    @Insert
    suspend fun insertDeclined(declined: DeclinedEntity)
}
