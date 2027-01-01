package com.unscroll.app.domain

import com.unscroll.app.data.LimitEntity
import com.unscroll.app.data.Preferences
import com.unscroll.app.data.focusScheduleRule
import com.unscroll.app.data.restrictedApp
import com.unscroll.app.data.summary
import com.unscroll.app.data.toRule
import com.unscroll.app.data.validateBackupPreferences
import com.unscroll.app.ui.matchedComparison
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class InsightsAndUsageTest {
    @Test fun weekWindowRunsSundayThroughSaturdayAcrossYearBoundary() {
        val thursday = LocalDate.of(2026, 12, 31)
        val start = weekStart(thursday)
        val dates = weekDates(start)
        assertEquals(LocalDate.of(2026, 12, 27), start)
        assertEquals(DayOfWeek.SUNDAY, dates.first().dayOfWeek)
        assertEquals(DayOfWeek.SATURDAY, dates.last().dayOfWeek)
        assertEquals(LocalDate.of(2027, 1, 2), dates.last())
        assertEquals(7, dates.size)
    }

    @Test fun partialAndroidHistoryNeverOverwritesFullerPastDay() {
        val today = LocalDate.of(2026, 12, 31)
        val yesterday = today.minusDays(1)
        val partial = UsageSnapshot(
            apps = listOf(AppUsage("a", "A", 10_000L, 1)),
            available = true,
            historyAvailable = true
        )
        val fuller = UsageSnapshot(
            apps = listOf(AppUsage("a", "A", 600_000L, 4)),
            available = true,
            historyAvailable = true
        )
        assertFalse(shouldReplaceStoredDay(yesterday, today, partial, storedTotalMs = 300_000L))
        assertTrue(shouldReplaceStoredDay(yesterday, today, fuller, storedTotalMs = 300_000L))
        assertTrue(shouldReplaceStoredDay(today, today, partial, storedTotalMs = 300_000L))
        assertFalse(shouldReplaceStoredDay(today, today, UsageSnapshot(available = false), storedTotalMs = 0L))
    }

    @Test fun screenOffClosesActiveAppEvenAfterEarlierPause() {
        val events = listOf(
            ForegroundEvent("a", 0, true),
            ForegroundEvent("b", 10, true),
            ForegroundEvent("b", 20, false),
            ForegroundEvent("a", 30, true),
            ForegroundEvent("sys", 40, false, screenOff = true)
        )
        assertEquals(
            listOf(UsageSession("a", 0, 10), UsageSession("b", 10, 20), UsageSession("a", 30, 40)),
            SessionAggregator.sessions(events, 0, 100)
        )
    }

    @Test fun categoriesAggregateAndIgnoreZeroUsage() {
        val apps = listOf(
            AppUsage("g1", "Game 1", 60_000L, 1, "Games"),
            AppUsage("s1", "Social", 120_000L, 2, "Social"),
            AppUsage("g2", "Game 2", 90_000L, 1, "Games"),
            AppUsage("z", "Idle", 0L, 0, "Other")
        )
        assertEquals(
            listOf("Games" to 150_000L, "Social" to 120_000L),
            categoryTotals(apps)
        )
    }

    @Test fun focusScheduleRuleValidatesDaysAppsAndTimes() {
        val enabled = Preferences(
            focusApps = setOf("com.example.social"),
            focusScheduleEnabled = true,
            focusScheduleDays = 31, // Mon-Fri
            focusScheduleStart = 9 * 60,
            focusScheduleEnd = 12 * 60
        )
        val rule = focusScheduleRule(enabled)
        assertNotNull(rule)
        assertEquals(5, rule!!.schedule!!.days.size)
        assertNull(focusScheduleRule(enabled.copy(focusApps = emptySet())))
        assertNull(focusScheduleRule(enabled.copy(focusScheduleEnabled = false)))
        assertNull(focusScheduleRule(enabled.copy(focusScheduleStart = 12 * 60)))
    }

    @Test fun backupPreferencesValidationRejectsInvalidValues() {
        validateBackupPreferences("light", 180, 90, 31, 540, 720)
        assertTrue(runCatching { validateBackupPreferences("neon", 180, 0, 31, 540, 720) }.isFailure)
        assertTrue(runCatching { validateBackupPreferences("dark", 10, 0, 31, 540, 720) }.isFailure)
        assertTrue(runCatching { validateBackupPreferences("dark", 180, 45, 31, 540, 720) }.isFailure)
        assertTrue(runCatching { validateBackupPreferences("dark", 180, 0, 0, 540, 720) }.isFailure)
        assertTrue(runCatching { validateBackupPreferences("dark", 180, 0, 31, 600, 600) }.isFailure)
    }

    @Test fun matchedComparisonIgnoresFutureDaysAndPairsElapsedWeekdays() {
        val today = LocalDate.of(2026, 12, 31)
        val sun = LocalDate.of(2026, 12, 27)
        fun day(ms: Long, available: Boolean = true) = UsageSnapshot(
            apps = if (ms > 0) listOf(AppUsage("a", "A", ms, 1)) else emptyList(),
            available = available,
            historyAvailable = available
        )
        val current = (0L..6L).map { offset ->
            val d = sun.plusDays(offset)
            d to if (d < today) day(120_000L) else day(0L, available = false)
        }
        val previous = (0L..6L).map { offset -> sun.minusDays(7).plusDays(offset) to day(60_000L) }
        val result = matchedComparison(current, previous, today)
        assertNotNull(result)
        assertEquals(4, result!!.days)
        assertEquals(480_000L, result.currentMs)
        assertEquals(240_000L, result.previousMs)
        val missingPrev = previous.map { it.first to day(0L, available = false) }
        assertNull(matchedComparison(current, missingPrev, today))
    }

    @Test fun hourlyRoundTripAndMalformedFallback() {
        val sample = List(24) { if (it == 9) 120_000L else if (it == 21) 45_000L else 0L }
        assertEquals(sample, decodeHourly(encodeHourly(sample)))
        assertEquals(List(24) { 0L }, decodeHourly("bad,data"))
        assertEquals(List(24) { 0L }, decodeHourly(null))
    }

    @Test fun openingsLimitEnforcesDailyLaunchCount() {
        val rule = LimitEntity(id = 7, packageName = "test.social", label = "Social", minutes = 5, mode = "OPENINGS")
        assertEquals("5 opens daily", rule.summary())
        assertEquals(RuleType.OPENINGS, rule.toRule().type)
        val under = UsageSnapshot(apps = listOf(AppUsage("test.social", "Social", 10_000L, 4)), available = true)
        val hit = UsageSnapshot(apps = listOf(AppUsage("test.social", "Social", 10_000L, 5)), available = true)
        assertFalse(restrictedApp("test.social", listOf(rule), under))
        assertTrue(restrictedApp("test.social", listOf(rule), hit))
    }

    @Test fun categoryOverridesApplyAndOvernightFocusCrossesMidnight() {
        val apps = listOf(AppUsage("app.one", "One", 60_000L, 1, "Other"))
        assertEquals(listOf("Productivity" to 60_000L), categoryTotals(apps, mapOf("app.one" to "Productivity")))

        val overnight = Preferences(
            focusApps = setOf("test.social"),
            focusScheduleEnabled = true,
            focusScheduleDays = 1 shl (DayOfWeek.MONDAY.value - 1),
            focusScheduleStart = 22 * 60,
            focusScheduleEnd = 6 * 60
        )
        val rule = focusScheduleRule(overnight)!!
        val monLate = ZonedDateTime.of(2026, 12, 28, 23, 0, 0, 0, ZoneId.of("UTC"))
        val tueEarly = ZonedDateTime.of(2026, 12, 29, 5, 30, 0, 0, ZoneId.of("UTC"))
        val tueDay = ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, ZoneId.of("UTC"))
        val schedule = requireNotNull(rule.schedule)
        assertTrue(schedule.contains(monLate))
        assertTrue(schedule.contains(tueEarly))
        assertFalse(schedule.contains(tueDay))
    }
}
