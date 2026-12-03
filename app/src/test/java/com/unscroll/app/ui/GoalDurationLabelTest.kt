package com.unscroll.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GoalDurationLabelTest {
    @Test fun wholeHoursStayCompactWithoutHidingPartialHours() {
        assertEquals("30m",goalDurationLabel(30))
        assertEquals("3h",goalDurationLabel(180))
        assertEquals("3h 30m",goalDurationLabel(210))
        assertEquals("8h",goalDurationLabel(480))
    }
}
