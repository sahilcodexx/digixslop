package com.unscroll.app.data

import com.unscroll.app.domain.*
import com.unscroll.app.ui.comparisonLabel
import com.unscroll.app.ui.parseRuleTime
import com.unscroll.app.ui.individualAppLimit
import com.unscroll.app.ui.matchesAppSearch
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class RestrictionTest {
    private val now=ZonedDateTime.of(2026,12,15,23,30,0,0,ZoneId.of("UTC"))
    private fun rule(mode: String="DAILY")=LimitEntity(1,"test.social","Social",30,mode=mode)
    @Test fun searchAcceptsSpacesCaseAndPackageNames() {
        val app=AppUsage("com.aro.music","Aro",0,0)
        assertTrue(matchesAppSearch(app,"  ARO "))
        assertTrue(matchesAppSearch(app,"com.aro"))
        assertTrue(matchesAppSearch(app,"  "))
        assertFalse(matchesAppSearch(app,"Instagram"))
    }
    @Test fun blockedAppearanceUsesTheActualBoundaryAndEnabledState() {
        val limit=rule("PERSISTENT").copy(minutes=2,usedMs=118266)
        assertFalse(restrictedApp("test.social",listOf(limit),UsageSnapshot()))
        assertTrue(restrictedApp("test.social",listOf(limit.copy(usedMs=120000)),UsageSnapshot()))
        assertFalse(restrictedApp("test.social",listOf(limit.copy(usedMs=120000,enabled=false)),UsageSnapshot()))
    }
    @Test fun remainingTimeDoesNotShowZeroBeforeTheLimitIsReached() {
        val limit=rule("PERSISTENT").copy(minutes=2)
        assertEquals("2m remaining",limit.summary())
        assertEquals("<1m remaining",limit.copy(usedMs=90_000).summary())
        assertEquals("Locked until changed",limit.copy(usedMs=120_000).summary())
    }
    @Test fun appRowsEditOnlyTheirIndividualTimeLimit() {
        val shared=rule().copy(id=2,members="test.video")
        val schedule=rule("SCHEDULE").copy(id=3)
        val individual=rule("PERSISTENT").copy(id=4)
        assertEquals(individual,individualAppLimit(listOf(shared,schedule,individual),"test.social"))
        assertNull(individualAppLimit(listOf(shared,schedule),"test.video"))
        assertNull(individualAppLimit(listOf(individual),"test.other"))
    }
    @Test fun persistentBudgetDoesNotResetAtMidnight() {
        val limit=rule("PERSISTENT")
        listOf(now,now.plusHours(2),now.plusDays(5)).forEach { time ->
            assertNotNull(RuleEngine.evaluate(listOf(limit.toRule()),RuleContext("test.social",time,persistentMs=mapOf(1L to 1_800_000L))))
        }
        assertNull(RuleEngine.evaluate(listOf(limit.copy(minutes=45).toRule()),RuleContext("test.social",now,persistentMs=mapOf(1L to 1_800_000L))))
    }
    @Test fun sharedBudgetIsOneAllowanceAcrossAllMembers() {
        val limit=rule().copy(members="test.video,test.social,test.chat")
        assertEquals(3,limit.packages().size)
        assertNotNull(RuleEngine.evaluate(listOf(limit.toRule()),RuleContext("test.video",now,usedMs=mapOf("test.social" to 1_000_000L,"test.chat" to 800_000L))))
        assertNull(RuleEngine.evaluate(listOf(limit.toRule()),RuleContext("test.other",now,usedMs=mapOf("test.social" to 9_000_000L))))
    }
    @Test fun scheduleCrossesMidnightAndWakesAtItsNextBoundary() {
        val limit=rule("SCHEDULE").copy(days=1 shl (DayOfWeek.TUESDAY.value-1),startMinute=22*60,endMinute=7*60)
        val schedule=limit.schedule()
        assertTrue(schedule.contains(now)); assertTrue(schedule.contains(now.plusHours(5)))
        assertFalse(schedule.contains(now.plusHours(8)))
        assertEquals(7*3_600_000L+30*60_000L,schedule.nextBoundary(now))
        assertNotNull(RuleEngine.evaluate(listOf(limit.toRule()),RuleContext("test.social",now)))
    }
    @Test fun scheduleBoundaryUsesZoneRulesAcrossDst() {
        val start=ZonedDateTime.of(2026,11,1,0,30,0,0,ZoneId.of("America/New_York"))
        val schedule=Schedule(setOf(DayOfWeek.SUNDAY),LocalTime.of(1,0),LocalTime.of(3,0))
        assertEquals(30*60_000L,schedule.nextBoundary(start))
        assertEquals(180*60_000L,schedule.nextBoundary(start.plusMinutes(30)))
    }
    @Test fun invalidRulesCannotReachStorage() {
        listOf(rule().copy(minutes=0),rule().copy(mode="UNKNOWN"),rule().copy(members="bad,package!"),
            rule().copy(usedMs=-1),rule("SCHEDULE").copy(startMinute=420),rule().copy(days=0)).forEach {
            assertTrue(runCatching { it.validate() }.isFailure)
        }
        rule("PERSISTENT").validate()
    }
    @Test fun clockInputAndCounterBoundariesAreValidated() {
        assertEquals(0,parseRuleTime("00:00")); assertEquals(1439,parseRuleTime("23:59"))
        assertNull(parseRuleTime("24:00")); assertNull(parseRuleTime("7:30")); assertNull(parseRuleTime("12:65"))
        assertEquals(Long.MAX_VALUE,accumulatedUsage(Long.MAX_VALUE-1,50))
        assertEquals(110L,accumulatedUsage(100,10))
        assertEquals(12_000L,reminderLead(60_000))
        assertEquals(300_000L,reminderLead(1_800_000))
    }
    @Test fun missingHistoryNeverProducesAnInventedPercentage() {
        fun week(time: Long)=List(7) { UsageSnapshot(apps=listOf(AppUsage("test.social","Social",time,1)),available=true,historyAvailable=true) }
        assertEquals("50% less than the previous week",comparisonLabel(week(50),week(100)))
        assertEquals("50% more than the previous week",comparisonLabel(week(150),week(100)))
        assertEquals("More recorded history needed",comparisonLabel(week(100),week(100).drop(1)))
        assertEquals("More recorded history needed",comparisonLabel(week(100),week(100).map { it.copy(historyAvailable=false) }))
        assertEquals("No usage in either week",comparisonLabel(week(0),week(0)))
    }
}
