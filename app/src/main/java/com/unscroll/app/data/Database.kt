package com.unscroll.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "daily_usage", primaryKeys = ["date", "packageName"])
data class DailyUsageEntity(val date: String, val packageName: String, val label: String, val durationMs: Long, val openings: Int)
@Entity(tableName = "daily_hourly")
data class DailyHourlyEntity(@PrimaryKey val date: String, val hourly: String, @ColumnInfo(defaultValue="0") val unlocks: Int = 0)
@Entity(tableName = "blocking_rules")
data class LimitEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val packageName: String, val label: String, val minutes: Int, val enabled: Boolean = true,
    @ColumnInfo(defaultValue="'DAILY'") val mode: String = "DAILY",
    @ColumnInfo(defaultValue="''") val members: String = "",
    @ColumnInfo(defaultValue="127") val days: Int = 127,
    @ColumnInfo(defaultValue="1320") val startMinute: Int = 1320,
    @ColumnInfo(defaultValue="420") val endMinute: Int = 420,
    @ColumnInfo(defaultValue="0") val usedMs: Long = 0,
    @ColumnInfo(defaultValue="0") val checkpointAt: Long = 0
)
@Entity(tableName = "focus_sessions")
data class FocusEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val endedAt: Long, val durationMs: Long, val label: String, val completed: Boolean)
@Dao
interface UnscrollDao {
    @Query("SELECT * FROM daily_usage WHERE date BETWEEN :from AND :to ORDER BY date, durationMs DESC")
    fun usage(from: String, to: String): Flow<List<DailyUsageEntity>>
    @Query("SELECT * FROM daily_hourly WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun hourlyRange(from: String, to: String): List<DailyHourlyEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertHourly(row: DailyHourlyEntity)
    @Query("DELETE FROM daily_hourly WHERE date < :date") suspend fun deleteHourlyBefore(date: String)
    @Query("DELETE FROM daily_hourly") suspend fun clearHourly()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertUsage(rows: List<DailyUsageEntity>)
    @Query("DELETE FROM daily_usage WHERE date = :date") suspend fun deleteDay(date: String)
    @Transaction suspend fun replaceDay(date: String, rows: List<DailyUsageEntity>) { deleteDay(date); upsertUsage(rows) }
    @Query("SELECT * FROM blocking_rules ORDER BY label") fun limits(): Flow<List<LimitEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveLimit(limit: LimitEntity)
    @Query("DELETE FROM blocking_rules WHERE id = :id") suspend fun deleteLimit(id: Long)
    @Query("SELECT * FROM focus_sessions ORDER BY endedAt DESC") fun focusHistory(): Flow<List<FocusEntity>>
    @Query("SELECT * FROM daily_usage ORDER BY date, packageName") suspend fun allUsage(): List<DailyUsageEntity>
    @Query("SELECT * FROM blocking_rules") suspend fun allLimits(): List<LimitEntity>
    @Query("SELECT * FROM focus_sessions") suspend fun allFocus(): List<FocusEntity>
    @Query("DELETE FROM daily_usage WHERE date < :date") suspend fun deleteBefore(date: String)
    @Query("DELETE FROM daily_usage") suspend fun clearUsage()
    @Query("DELETE FROM blocking_rules") suspend fun clearLimits()
    @Query("DELETE FROM focus_sessions") suspend fun clearFocus()
    @Query("SELECT COALESCE(MAX(id), 0) FROM focus_sessions") suspend fun latestFocusId(): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun saveFocus(session: FocusEntity): Long
}
@Database(entities = [DailyUsageEntity::class, DailyHourlyEntity::class, LimitEntity::class, FocusEntity::class], version = 3, exportSchema = true)
abstract class UnscrollDatabase : RoomDatabase() { abstract fun dao(): UnscrollDao }

val RULE_MIGRATION = object : androidx.room.migration.Migration(1,2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        listOf("mode TEXT NOT NULL DEFAULT 'DAILY'", "members TEXT NOT NULL DEFAULT ''",
            "days INTEGER NOT NULL DEFAULT 127", "startMinute INTEGER NOT NULL DEFAULT 1320",
            "endMinute INTEGER NOT NULL DEFAULT 420", "usedMs INTEGER NOT NULL DEFAULT 0",
            "checkpointAt INTEGER NOT NULL DEFAULT 0").forEach { db.execSQL("ALTER TABLE blocking_rules ADD COLUMN $it") }
    }
}

val HOURLY_MIGRATION = object : androidx.room.migration.Migration(2,3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `daily_hourly` (`date` TEXT NOT NULL, `hourly` TEXT NOT NULL, `unlocks` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`date`))")
    }
}
