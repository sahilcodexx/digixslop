package com.unscroll.app.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class DomainTest {
    private val monday=ZonedDateTime.of(2026,11,23,23,30,0,0,ZoneId.of("UTC"))
    @Test fun midnightScheduleUsesPreviousDaysMembership() {
        val s=Schedule(setOf(DayOfWeek.MONDAY),LocalTime.of(22,0),LocalTime.of(7,0))
        assertTrue(s.contains(monday)); assertTrue(s.contains(monday.plusHours(7)))
        assertFalse(s.contains(monday.plusHours(9))); assertFalse(s.contains(monday.plusDays(1)))
    }
    @Test fun safetyOverridesEveryRestriction() {
        val r=Rule(1,setOf("dial"),RuleType.DAILY_TIME,0)
        assertNull(RuleEngine.evaluate(listOf(r),RuleContext("dial",monday,safePackages=setOf("dial"))))
    }
    @Test fun allowanceNeverOverridesSecondRule() {
        val a=Rule(1,setOf("social"),RuleType.DAILY_TIME,0,allowsTemporary=true)
        val b=Rule(2,setOf("social"),RuleType.FOCUS)
        val c=RuleContext("social",monday,focusActive=true,allowances=mapOf(1L to monday.plusMinutes(5).toInstant()))
        assertEquals(2L,RuleEngine.evaluate(listOf(a,b),c)?.ruleId)
    }
    @Test fun expiredAllowanceDoesNotAllowAccess() {
        assertNotNull(RuleEngine.evaluate(listOf(Rule(1,setOf("x"),RuleType.DAILY_TIME,0,allowsTemporary=true)),RuleContext("x",monday,allowances=mapOf(1L to monday.toInstant()))))
    }
    @Test fun sharedBudgetSumsApps() {
        val r=Rule(1,setOf("a","b"),RuleType.DAILY_TIME,100)
        assertNotNull(RuleEngine.evaluate(listOf(r),RuleContext("a",monday,usedMs=mapOf("a" to 40L,"b" to 60L))))
    }
    @Test fun disabledRulesDoNotBlock() {
        assertNull(RuleEngine.evaluate(listOf(Rule(1,setOf("x"),RuleType.DAILY_TIME,0,enabled=false)),RuleContext("x",monday)))
    }
    @Test fun duplicateEventsDoNotDuplicateDuration() {
        val events=listOf(ForegroundEvent("a",0,true),ForegroundEvent("a",0,true),ForegroundEvent("a",10,true),ForegroundEvent("a",50,false))
        assertEquals(listOf(UsageSession("a",0,50)),SessionAggregator.sessions(events,0,100))
    }
    @Test fun carryInIsClippedAndOpenSessionEndsAtQueryBoundary() {
        assertEquals(listOf(UsageSession("a",20,40)),SessionAggregator.sessions(listOf(ForegroundEvent("a",10,true)),20,40))
    }
    @Test fun appSwitchClosesPreviousSession() {
        assertEquals(listOf(UsageSession("a",0,30),UsageSession("b",30,50)),SessionAggregator.sessions(listOf(ForegroundEvent("a",0,true),ForegroundEvent("b",30,true),ForegroundEvent("a",35,false)),0,50))
    }
    @Test fun focusUsesMonotonicClockAndClampsAtZero() {
        val c=FocusClock(1000,100,1,true)
        assertEquals(500L,c.remaining(600,1)); assertEquals(0L,c.remaining(5000,1))
    }
    @Test fun rebootDoesNotConsumeUnknownElapsedTime() { assertEquals(1000L,FocusClock(1000,100,1,true).remaining(10000,2)) }
    @Test fun pausedFocusDoesNotAdvance() { assertEquals(1000L,FocusClock(1000,100,1,false).remaining(10000,1)) }
}

class RuleBoundaryTest {
    private val now=ZonedDateTime.of(2026,11,27,12,0,0,0,ZoneId.of("Asia/Kolkata"))
    @Test fun dailyLimitAllowsUntilExactBoundary() {
        val r=Rule(1,setOf("x"),RuleType.DAILY_TIME,60000)
        assertNull(RuleEngine.evaluate(listOf(r),RuleContext("x",now,usedMs=mapOf("x" to 59999L))))
        assertNotNull(RuleEngine.evaluate(listOf(r),RuleContext("x",now,usedMs=mapOf("x" to 60000L))))
        assertNull(RuleEngine.evaluate(listOf(r),RuleContext("x",now.plusDays(1),usedMs=mapOf("x" to 0L))))
    }
    @Test fun unrelatedAndDisabledRulesCannotWin() {
        val rules=listOf(Rule(1,setOf("y"),RuleType.DAILY_TIME,0),Rule(2,setOf("x"),RuleType.DAILY_TIME,0,enabled=false),Rule(3,setOf("x"),RuleType.FOCUS))
        assertEquals(3L,RuleEngine.evaluate(rules,RuleContext("x",now,focusActive=true))?.ruleId)
    }
    @Test fun delayAndCooldownUseExclusiveEndBoundaries() {
        val delay=Rule(1,setOf("x"),RuleType.DELAY,10000)
        assertNotNull(RuleEngine.evaluate(listOf(delay),RuleContext("x",now,openingWaitMs=9999)))
        assertNull(RuleEngine.evaluate(listOf(delay),RuleContext("x",now,openingWaitMs=10000)))
        val cooldown=Rule(2,setOf("x"),RuleType.COOLDOWN,20000)
        assertNotNull(RuleEngine.evaluate(listOf(cooldown),RuleContext("x",now,sinceLastCloseMs=19999)))
        assertNull(RuleEngine.evaluate(listOf(cooldown),RuleContext("x",now,sinceLastCloseMs=20000)))
    }
    @Test fun openingAndSessionRulesHaveDeterministicPrecedence() {
        val rules=listOf(Rule(10,setOf("x"),RuleType.SESSION,100),Rule(20,setOf("x"),RuleType.OPENINGS,5))
        assertEquals(20L,RuleEngine.evaluate(rules,RuleContext("x",now,launches=mapOf("x" to 5),sessionMs=100))?.ruleId)
        assertEquals(RuleEngine.evaluate(rules,RuleContext("x",now,launches=mapOf("x" to 5),sessionMs=100)),RuleEngine.evaluate(rules.reversed(),RuleContext("x",now,launches=mapOf("x" to 5),sessionMs=100)))
    }
    @Test fun scheduleRespectsLocalTimeAcrossDaylightSavingTransition() {
        val schedule=Schedule(setOf(DayOfWeek.SUNDAY),LocalTime.of(1,0),LocalTime.of(3,0))
        val first=ZonedDateTime.of(2026,11,1,1,30,0,0,ZoneId.of("America/New_York")).withEarlierOffsetAtOverlap()
        val second=first.withLaterOffsetAtOverlap()
        assertTrue(schedule.contains(first)); assertTrue(schedule.contains(second))
        assertFalse(schedule.contains(first.withHour(3)))
    }
    @Test fun emptyAndUnmatchedPauseStreamsAreSafe() {
        assertTrue(SessionAggregator.sessions(emptyList(),0,100).isEmpty())
        assertTrue(SessionAggregator.sessions(listOf(ForegroundEvent("x",10,false)),0,100).isEmpty())
    }
}
