package com.unscroll.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageChartTest {
    @Test fun emptyAndZeroHistoryProduceNoFilledBars() {
        assertTrue(usageFractions(emptyList()).isEmpty())
        assertEquals(listOf(0f,0f,0f),usageFractions(listOf(0L,0L,0L)))
    }
    @Test fun relativeHeightKeepsActualProportionsAndZeroIntervals() {
        assertEquals(listOf(0f,.5f,1f,0f),usageFractions(listOf(0L,30L,60L,0L)))
    }
    @Test fun negativeAndLargeValuesCannotMakeInvalidDrawingSizes() {
        val values=usageFractions(listOf(-1L,0L,Long.MAX_VALUE/2,Long.MAX_VALUE))
        assertEquals(0f,values[0],0f)
        assertEquals(.5f,values[2],.0001f)
        assertEquals(1f,values[3],0f)
        assertTrue(values.all { it.isFinite() && it in 0f..1f })
    }
    @Test fun axisLabelsCoverSecondsMinutesAndHours() {
        assertEquals("0",chartAxisLabel(0))
        assertEquals("<1s",chartAxisLabel(500))
        assertEquals("30s",chartAxisLabel(30_000))
        assertEquals("47m",chartAxisLabel(47*60_000))
        assertEquals("2h 0m",chartAxisLabel(2*60*60_000))
    }
    @Test fun almostReachedGoalNeverShowsZeroMinutesRemaining() {
        assertEquals("<1m left today",goalStatusLabel(1))
        assertEquals("<1m left today",goalStatusLabel(59_999))
        assertEquals("1m left today",goalStatusLabel(60_000))
        assertEquals("Daily goal reached",goalStatusLabel(0))
        assertEquals("Daily goal reached",goalStatusLabel(-1))
    }
}
