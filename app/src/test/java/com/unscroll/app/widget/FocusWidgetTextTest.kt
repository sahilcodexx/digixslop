package com.unscroll.app.widget

import com.unscroll.app.domain.FocusClock
import org.junit.Assert.*
import org.junit.Test

class FocusWidgetTextTest {
    @Test fun idleOffersRealStartActions() {
        val text=focusWidgetText(FocusClock(0,0,1,false),0,"12:00")
        assertEquals("Ready",text.value)
        assertEquals("Start 25 min",text.primary)
        assertEquals("50 min",text.secondary)
    }
    @Test fun runningShowsEndTimeAndPauseInsteadOfAStaleCountdown() {
        val text=focusWidgetText(FocusClock(300_000,0,1,true),180_000,"12:30")
        assertEquals("Focusing",text.value)
        assertEquals("Ends at 12:30",text.detail)
        assertEquals("Pause",text.primary)
        assertEquals("End",text.secondary)
    }
    @Test fun pausePreservesSubMinutePrecision() {
        val text=focusWidgetText(FocusClock(30_000,0,1,false),30_000,"12:00")
        assertEquals("Paused",text.value)
        assertEquals("<1m remaining",text.detail)
        assertEquals("Resume",text.primary)
    }
    @Test fun expiredClockNeverOffersPauseOrNegativeTime() {
        val text=focusWidgetText(FocusClock(300_000,0,1,true),0,"12:00")
        assertEquals("Complete",text.value)
        assertEquals("Focus again",text.primary)
    }
}
