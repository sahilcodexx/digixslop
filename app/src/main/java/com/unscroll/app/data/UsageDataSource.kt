package com.unscroll.app.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import com.unscroll.app.domain.*
import java.time.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive

class UsageDataSource(private val context: Context) {
    private val labels=java.util.concurrent.ConcurrentHashMap<String,String>()
    fun hasAccess(): Boolean = context.getSystemService(AppOpsManager::class.java).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    suspend fun read(date: LocalDate): UsageSnapshot = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext UsageSnapshot()
        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis())
        if (end <= start) return@withContext UsageSnapshot(available = true)
        val manager = context.getSystemService(UsageStatsManager::class.java)
        val events = manager.queryEvents(start - 86_400_000, end)
        val foreground = mutableListOf<ForegroundEvent>()
        val openings = mutableMapOf<String, Int>()
        var unlocks = 0
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            events.getNextEvent(event)
            val pkg = event.packageName ?: ""
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    foreground += ForegroundEvent(pkg, event.timeStamp, true)
                    if (event.timeStamp >= start) openings[pkg] = (openings[pkg] ?: 0) + 1
                }
                UsageEvents.Event.ACTIVITY_PAUSED -> foreground += ForegroundEvent(pkg, event.timeStamp, false)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> foreground.lastOrNull { it.resumed }?.let { foreground += ForegroundEvent(it.packageName, event.timeStamp, false) }
                UsageEvents.Event.KEYGUARD_HIDDEN -> if (event.timeStamp >= start) unlocks++
            }
        }
        val sessions = SessionAggregator.sessions(foreground, start, end).filter { it.packageName != context.packageName }
        val hourly = MutableList(24) { 0L }
        sessions.forEach { s ->
            var cursor = s.start
            while (cursor < s.end) {
                val local = Instant.ofEpochMilli(cursor).atZone(zone)
                val next = minOf(s.end, local.plusHours(1).withMinute(0).withSecond(0).withNano(0).toInstant().toEpochMilli())
                if (next <= cursor) break
                hourly[local.hour] += next - cursor; cursor = next
            }
        }
        val apps = sessions.groupBy { it.packageName }.map { (pkg, ss) ->
            val label = labels.getOrPut(pkg) { runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg.substringAfterLast('.')) }
            AppUsage(pkg, label, ss.sumOf { it.end - it.start }, openings[pkg] ?: 0)
        }.sortedByDescending { it.durationMs }
        UsageSnapshot(apps, hourly, unlocks, true)
    }
}
