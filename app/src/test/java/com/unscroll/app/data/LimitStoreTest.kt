package com.unscroll.app.data

import com.unscroll.app.domain.AppUsage
import com.unscroll.app.domain.UsageSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private class FakeDao(initialLimits: List<LimitEntity>) : UnscrollDao {
    val rows = initialLimits.associateBy { it.id }.toMutableMap()
    override fun usage(from: String, to: String): Flow<List<DailyUsageEntity>> = flowOf(emptyList())
    override suspend fun hourlyRange(from: String, to: String): List<DailyHourlyEntity> = emptyList()
    override suspend fun upsertHourly(row: DailyHourlyEntity) {}
    override suspend fun deleteHourlyBefore(date: String) {}
    override suspend fun clearHourly() {}
    override suspend fun upsertUsage(rows: List<DailyUsageEntity>) {}
    override suspend fun deleteDay(date: String) {}
    override fun limits(): Flow<List<LimitEntity>> = flowOf(rows.values.toList())
    override suspend fun saveLimit(limit: LimitEntity) { rows[limit.id] = limit }
    override suspend fun deleteLimit(id: Long) { rows.remove(id) }
    override fun focusHistory(): Flow<List<FocusEntity>> = flowOf(emptyList())
    override suspend fun allUsage(): List<DailyUsageEntity> = emptyList()
    override suspend fun allLimits(): List<LimitEntity> = rows.values.toList()
    override suspend fun allFocus(): List<FocusEntity> = emptyList()
    override suspend fun deleteBefore(date: String) {}
    override suspend fun clearUsage() {}
    override suspend fun clearLimits() { rows.clear() }
    override suspend fun clearFocus() {}
    override suspend fun latestFocusId(): Long = 0L
    override suspend fun saveFocus(session: FocusEntity): Long = session.id
}

class LimitStoreTest {
    @Test fun checkpointAccumulatesUsageExcludesBlockedPackageAndHandlesBackwardClock() = runBlocking {
        var now = 2_000L
        val dao = FakeDao(
            listOf(LimitEntity(id = 1, packageName = "test.social", label = "Social", minutes = 10, mode = "PERSISTENT", usedMs = 1_000L, checkpointAt = 1_000L))
        )
        val store = LimitStore(
            dao = dao,
            read = { _, _ -> UsageSnapshot(apps = listOf(AppUsage("test.social", "Social", 500L, 1)), available = true, historyAvailable = true) },
            now = { now }
        )

        val updated = store.checkpoint().single()
        assertEquals(1_500L, updated.usedMs)
        assertEquals(2_000L, updated.checkpointAt)

        // Blocked package time must not be counted.
        now = 3_000L
        store.setBlockedPackage("test.social")
        val whileBlocked = store.checkpoint().single()
        assertEquals(2_000L, whileBlocked.usedMs) // charged up to 2_000->3_000 before blocking took effect
        now = 4_000L
        val stillBlocked = store.checkpoint().single()
        assertEquals(2_000L, stillBlocked.usedMs)

        // Backward wall-clock jump moves checkpoint back without subtracting usedMs.
        now = 1_500L
        val afterJump = store.checkpoint().single()
        assertEquals(2_000L, afterJump.usedMs)
        assertEquals(1_500L, afterJump.checkpointAt)
    }
}
