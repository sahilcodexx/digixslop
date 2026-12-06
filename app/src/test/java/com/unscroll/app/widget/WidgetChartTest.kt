package com.unscroll.app.widget

import org.junit.Assert.*
import org.junit.Test

class WidgetChartTest {
    @Test fun acceptsExactlyTwentyFourRealNonnegativeReadings() {
        val readings=List(24) { it*60_000L }
        assertEquals(readings,parseWidgetHours(readings.joinToString(",")))
        assertEquals(List(24) { 0L },parseWidgetHours(List(24) { "0" }.joinToString(",")))
    }
    @Test fun incompleteOrCorruptCacheDoesNotCreateAChart() {
        assertNull(parseWidgetHours(null))
        assertNull(parseWidgetHours(""))
        assertNull(parseWidgetHours("1,2"))
        assertNull(parseWidgetHours(List(24) { if(it==4) "-1" else "0" }.joinToString(",")))
        assertNull(parseWidgetHours(List(24) { "not-a-number" }.joinToString(",")))
    }
}
