package com.unscroll.app.domain

import java.time.LocalDate

/** Elapsed deadlines are valid only in the boot where the grant was made. */
data class BreakGrant(val boot: Int, val expires: Long, val nextAllowed: Long) {
    fun active(now: Long, currentBoot: Int) = currentBoot == boot && now < expires
    fun eligible(now: Long, currentBoot: Int) = currentBoot != boot || now >= nextAllowed
}
fun bedtimeActive(minute: Int, start: Int, end: Int): Boolean =
    if (start == end) false else if (start < end) minute in start until end else minute >= start || minute < end

fun nextBedtimeBoundary(now: java.time.ZonedDateTime, start: Int, end: Int): Long = listOf(start,end).minOf { minute ->
    var next=now.toLocalDate().atTime(minute/60,minute%60).atZone(now.zone)
    if(!next.isAfter(now)) next=now.toLocalDate().plusDays(1).atTime(minute/60,minute%60).atZone(now.zone)
    java.time.Duration.between(now,next).toMillis()
}

data class WeeklyReview(val goalDays: Int, val recordedDays: Int, val topApp: String?, val savedMs: Long?, val topAppPackage: String? = null)
fun weeklyReview(days: List<Pair<LocalDate, UsageSnapshot>>, previous: List<Pair<LocalDate, UsageSnapshot>>, goal: Int, today: LocalDate): WeeklyReview {
    val complete = days.filter { it.first < today && it.second.available && it.second.historyAvailable }
    val before = previous.filter { it.first < today.minusDays(7) && it.second.available && it.second.historyAvailable }
    val topEntry = complete.flatMap { it.second.apps }.groupBy { it.packageName }.values.maxByOrNull { rows -> rows.sumOf { it.durationMs } }?.first()
    // Compare matching weekdays only; missing history must never look like time saved.
    val paired = complete.mapNotNull { (date, value) -> before.firstOrNull { it.first == date.minusDays(7) }?.let { it.second.totalMs - value.totalMs } }
    return WeeklyReview(complete.count { it.second.totalMs <= goal * 60_000L }, complete.size, topEntry?.label,
        if (paired.size == complete.size && paired.isNotEmpty()) paired.sum() else null, topEntry?.packageName)
}
