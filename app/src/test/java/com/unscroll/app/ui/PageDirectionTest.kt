package com.unscroll.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PageDirectionTest {
    @Test fun rootTabsFollowTheirVisualOrder() {
        assertEquals(1,pageDirection("Today","Insights"))
        assertEquals(1,pageDirection("Limits","Focus"))
        assertEquals(-1,pageDirection("Focus","Today"))
        assertEquals(-1,pageDirection("Insights","Today",pop=true))
    }

    @Test fun detailPushAndBackUseOppositeDirections() {
        assertEquals(1,pageDirection("Today","Settings"))
        assertEquals(1,pageDirection("Settings","Privacy"))
        assertEquals(-1,pageDirection("Privacy","Settings",pop=true))
        assertEquals(-1,pageDirection("Settings","Today",pop=true))
    }

    @Test fun initialAndUnknownRoutesStillHaveAValidDirection() {
        assertEquals(1,pageDirection(null,"Today"))
        assertEquals(1,pageDirection("Today","Today"))
        assertEquals(-1,pageDirection(null,null,pop=true))
    }
}
