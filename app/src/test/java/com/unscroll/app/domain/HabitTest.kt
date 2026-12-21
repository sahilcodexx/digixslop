package com.unscroll.app.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class HabitTest {
    @Test fun bedtimeCrossesMidnightAndExcludesWakeup() {
        assertFalse(bedtimeActive(1319,1320,420))
        assertTrue(bedtimeActive(1320,1320,420))
        assertTrue(bedtimeActive(0,1320,420))
        assertTrue(bedtimeActive(419,1320,420))
        assertFalse(bedtimeActive(420,1320,420))
        assertFalse(bedtimeActive(100,100,100))
        assertTrue(bedtimeActive(120,60,180))
        assertFalse(bedtimeActive(180,60,180))
    }
    @Test fun bedtimeDeadlineUsesRealTimeAcrossDaylightSaving() {
        val now=java.time.ZonedDateTime.of(2026,3,8,1,30,0,0,java.time.ZoneId.of("America/New_York"))
        assertEquals(30*60_000L,nextBedtimeBoundary(now,22*60,3*60))
    }
    @Test fun grantsExpireAndCooldownSurvivesExpiryButNotReboot() {
        val grant=BreakGrant(3,200,400)
        assertTrue(grant.active(199,3))
        assertFalse(grant.active(200,3))
        assertFalse(grant.eligible(399,3))
        assertTrue(grant.eligible(400,3))
        assertFalse(grant.active(1,4))
        assertTrue(grant.eligible(1,4))
    }
    private fun usage(minutes: Int,available: Boolean=true) = UsageSnapshot(
        apps=listOf(AppUsage("social","Social",minutes*60_000L,2)),available=available,historyAvailable=available)
    @Test fun reviewExcludesTodayAndMissingDaysAndComparesMatchingWeekdays() {
        val today=LocalDate.of(2026,12,20)
        val days=listOf(today to usage(10),today.minusDays(1) to usage(100),today.minusDays(2) to usage(0,false))
        val previous=listOf(today.minusDays(8) to usage(120))
        val review=weeklyReview(days,previous,110,today)
        assertEquals(1,review.recordedDays)
        assertEquals(1,review.goalDays)
        assertEquals(20*60_000L,review.savedMs)
        assertEquals("Social",review.topApp)
        assertNull(weeklyReview(days,emptyList(),110,today).savedMs)
    }
}
