package com.unscroll.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "daily_usage", primaryKeys = ["date", "packageName"])
data class DailyUsageEntity(val date: String, val packageName: String, val label: String, val durationMs: Long, val openings: Int)
@Entity(tableName = "blocking_rules")
data class LimitEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val packageName: String, val label: String, val minutes: Int, val enabled: Boolean = true)
@Entity(tableName = "focus_sessions")
data class FocusEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val endedAt: Long, val durationMs: Long, val label: String, val completed: Boolean)
@Dao
interface UnscrollDao {
    @Query("SELECT * FROM daily_usage WHERE date BETWEEN :from AND :to ORDER BY date, durationMs DESC")
    fun usage(from: String, to: String): Flow<List<DailyUsageEntity>>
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
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun saveFocus(session: FocusEntity)
}
@Database(entities = [DailyUsageEntity::class, LimitEntity::class, FocusEntity::class], version = 1, exportSchema = true)
abstract class UnscrollDatabase : RoomDatabase() { abstract fun dao(): UnscrollDao }
