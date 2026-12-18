package app.aloyplan.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.LocalDate
import java.time.LocalDateTime

class Converters {
    @TypeConverter
    fun dateToLong(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun longToDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun dateTimeToString(value: LocalDateTime?): String? = value?.toString()

    @TypeConverter
    fun stringToDateTime(value: String?): LocalDateTime? = value?.let(LocalDateTime::parse)
}

@Database(
    entities = [
        SessionEntity::class, ExerciseLogEntity::class, SetLogEntity::class, BalanceLogEntity::class,
        WalkEntity::class, ExerciseStateEntity::class, SettingsEntity::class, AppliedChangeEntity::class,
        DeclinedEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AloyDatabase : RoomDatabase() {
    abstract fun dao(): AloyDao

    companion object {
        fun open(context: Context): AloyDatabase =
            Room.databaseBuilder(context, AloyDatabase::class.java, "aloy-plan.db").build()
    }
}
