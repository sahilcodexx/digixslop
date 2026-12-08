package com.unscroll.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class LimitsWidgetStateTest {
    @Test fun setupActionsMatchMissingPrerequisites() {
        assertEquals("Add a limit",limitsWidgetState(0,0,false,false).action)
        assertEquals("Permission health",limitsWidgetState(2,2,false,false).page)
        assertEquals("Blocking access off",limitsWidgetState(2,2,true,false).status)
        assertEquals("All limits paused",limitsWidgetState(2,0,true,true).status)
        assertEquals("2 enabled",limitsWidgetState(3,2,true,true).status)
    }
}
