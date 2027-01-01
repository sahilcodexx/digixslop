package com.unscroll.app.domain

import java.time.*

data class AppUsage(val packageName: String, val label: String, val durationMs: Long, val openings: Int, val category: String = "Other")
data class UsageSnapshot(val apps: List<AppUsage> = emptyList(), val hourly: List<Long> = List(24) { 0L }, val unlocks: Int = 0, val available: Boolean = false, val historyAvailable: Boolean = false) {
    val totalMs: Long get() = apps.sumOf { it.durationMs }
}
data class ForegroundEvent(val packageName: String, val at: Long, val resumed: Boolean, val screenOff: Boolean = false)
data class UsageSession(val packageName: String, val start: Long, val end: Long)

/** Reconstruct one foreground stream; repeated resume/pause events cannot double count time.
 * A lookback before the requested interval supplies carry-in state. Multi-window is estimated. */
object SessionAggregator {
    fun sessions(events: List<ForegroundEvent>, start: Long, end: Long): List<UsageSession> {
        require(end >= start)
        val result = mutableListOf<UsageSession>()
        var active: String? = null
        var since = start
        fun close(at: Long) {
            val from = maxOf(since, start)
            val until = minOf(at, end)
            active?.let { if (until > from) result += UsageSession(it, from, until) }
        }
        events.distinct().sortedBy { it.at }.filter { it.at <= end }.forEach { event ->
            if (event.screenOff) { close(event.at); active = null }
            else if (event.resumed) {
                if (active != event.packageName) { close(event.at); active = event.packageName; since = event.at }
            } else if (event.packageName == active) { close(event.at); active = null }
        }
        close(end)
        return result
    }
}

enum class RuleType { DAILY_TIME, OPENINGS, SCHEDULE, SESSION, DELAY, COOLDOWN, FOCUS, PERSISTENT }
data class Schedule(val days: Set<DayOfWeek>, val start: LocalTime, val end: LocalTime) {
    fun contains(now: ZonedDateTime): Boolean {
        val time = now.toLocalTime()
        return if (start < end) now.dayOfWeek in days && time >= start && time < end
        else (now.dayOfWeek in days && time >= start) || (now.minusDays(1).dayOfWeek in days && time < end)
    }
}
data class Rule(val id: Long, val packages: Set<String>, val type: RuleType, val threshold: Long = 0, val enabled: Boolean = true, val schedule: Schedule? = null, val allowsTemporary: Boolean = false)
data class RuleContext(val packageName: String, val now: ZonedDateTime, val usedMs: Map<String, Long> = emptyMap(), val launches: Map<String, Int> = emptyMap(), val sessionMs: Long = 0, val sinceLastCloseMs: Long = Long.MAX_VALUE, val openingWaitMs: Long = 0, val focusActive: Boolean = false, val safePackages: Set<String> = emptySet(), val allowances: Map<Long, Instant> = emptyMap(), val persistentMs: Map<Long,Long> = emptyMap())
data class BlockDecision(val ruleId: Long, val reason: String)
object RuleEngine {
    fun evaluate(rules: List<Rule>, c: RuleContext): BlockDecision? {
        if (c.packageName in c.safePackages) return null
        // All applicable rules must permit access; an allowance never overrides a second rule.
        return rules.sortedWith(compareBy<Rule> { it.type.ordinal }.thenBy { it.id }).firstNotNullOfOrNull { rule ->
            if (!rule.enabled || c.packageName !in rule.packages) return@firstNotNullOfOrNull null
            if (rule.allowsTemporary && c.allowances[rule.id]?.isAfter(c.now.toInstant()) == true) return@firstNotNullOfOrNull null
            val blocked = when (rule.type) {
                RuleType.PERSISTENT -> (c.persistentMs[rule.id] ?: 0) >= rule.threshold
                RuleType.DAILY_TIME -> rule.packages.sumOf { c.usedMs[it] ?: 0 } >= rule.threshold
                RuleType.OPENINGS -> rule.packages.sumOf { c.launches[it] ?: 0 } >= rule.threshold
                RuleType.SCHEDULE -> rule.schedule?.contains(c.now) == true
                RuleType.SESSION -> c.sessionMs >= rule.threshold
                RuleType.DELAY -> c.openingWaitMs < rule.threshold
                RuleType.COOLDOWN -> c.sinceLastCloseMs < rule.threshold
                RuleType.FOCUS -> c.focusActive
            }
            if (blocked) BlockDecision(rule.id, when (rule.type) {
                RuleType.PERSISTENT -> "Your allowance is complete. Add time in Limits to use this app again."
                RuleType.DAILY_TIME -> "Your daily time budget is complete."
                RuleType.OPENINGS -> "Your opening budget is complete."
                RuleType.SCHEDULE -> "This is your protected time."
                RuleType.SESSION -> "Time for a break from this app."
                RuleType.DELAY -> "Take a moment before continuing."
                RuleType.COOLDOWN -> "Give yourself a little breathing room."
                RuleType.FOCUS -> "You’ve set this time aside to focus."
            }) else null
        }
    }
}

/** Elapsed realtime is authoritative on the same boot. A reboot pauses for explicit recovery. */
data class FocusClock(val remainingMs: Long, val anchorElapsedMs: Long, val bootId: Int, val running: Boolean, val totalMs: Long = remainingMs, val sessionId: Long = 0) {
    fun remaining(nowElapsed: Long, currentBoot: Int): Long =
        if (running && bootId == currentBoot) (remainingMs - (nowElapsed - anchorElapsedMs).coerceAtLeast(0)).coerceAtLeast(0) else remainingMs
}
fun durationLabel(ms: Long): String {
    val minutes = ms.coerceAtLeast(0) / 60_000
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

fun Schedule.nextBoundary(now: ZonedDateTime): Long = (-1L..8L).flatMap { offset ->
    val day=now.toLocalDate().plusDays(offset)
    if(day.dayOfWeek !in days) emptyList() else listOf(
        day.atTime(start).atZone(now.zone),day.plusDays(if(start<end) 0 else 1).atTime(end).atZone(now.zone))
}.filter { it.toInstant()>now.toInstant() }.minOfOrNull { Duration.between(now,it).toMillis() } ?: Long.MAX_VALUE

fun accumulatedUsage(previous: Long,increment: Long): Long {
    require(previous>=0 && increment>=0)
    return if(Long.MAX_VALUE-previous<increment) Long.MAX_VALUE else previous+increment
}

fun daysMaskToSet(days: Int): Set<DayOfWeek> = DayOfWeek.entries.filter { days and (1 shl (it.value - 1)) != 0 }.toSet()

fun weekStart(date: LocalDate): LocalDate =
    date.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

fun weekDates(sunday: LocalDate): List<LocalDate> = (0L..6L).map(sunday::plusDays)

/** Never let a pruned partial Android read overwrite a fuller saved past day. */
fun shouldReplaceStoredDay(day: LocalDate, today: LocalDate, incoming: UsageSnapshot, storedTotalMs: Long): Boolean = when {
    !incoming.available -> false
    day >= today -> incoming.historyAvailable || storedTotalMs == 0L
    else -> incoming.historyAvailable && incoming.totalMs >= storedTotalMs
}

val appCategories = listOf("Social", "Games", "Video", "Audio", "Productivity", "News", "Photos", "Maps", "Other")

fun encodeHourly(hourly: List<Long>): String = hourly.take(24).let { list ->
    if (list.size == 24) list else list + List(24 - list.size) { 0L }
}.joinToString(",") { it.coerceAtLeast(0L).toString() }

fun decodeHourly(raw: String?): List<Long> {
    val parsed = raw?.split(',')?.mapNotNull { it.toLongOrNull()?.coerceAtLeast(0L) } ?: return List(24) { 0L }
    return if (parsed.size == 24) parsed else List(24) { 0L }
}

fun categoryTotals(apps: List<AppUsage>, overrides: Map<String, String> = emptyMap()): List<Pair<String, Long>> =
    apps.filter { it.durationMs > 0L }
        .groupBy { overrides[it.packageName]?.takeIf { c -> c in appCategories } ?: it.category.ifBlank { "Other" } }
        .map { (category, rows) -> category to rows.sumOf { it.durationMs } }
        .sortedByDescending { it.second }
