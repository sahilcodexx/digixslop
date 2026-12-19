package com.unscroll.app.ui

import org.junit.Assert.*
import org.junit.Test

class ContourWaveTest {
    @Test fun highlightMovesFromOneRingToTheNext() {
        assertEquals(.68f,contourRingAlpha(0,0f),.0001f)
        assertEquals(.16f,contourRingAlpha(1,0f),.0001f)
        assertEquals(contourRingAlpha(0,.5f),contourRingAlpha(1,.5f),.0001f)
        assertEquals(.16f,contourRingAlpha(0,1f),.0001f)
        assertEquals(.68f,contourRingAlpha(1,1f),.0001f)
    }
    @Test fun pulseLoopsWithoutFlashingAndStaysInOpacityBounds() {
        repeat(4) { ring ->
            assertEquals(contourRingAlpha(ring,0f),contourRingAlpha(ring,4f),.0001f)
            (0..400).forEach { frame -> assertTrue(contourRingAlpha(ring,frame/100f) in 0.16f..0.68001f) }
            assertEquals(contourRingAlpha(ring,-.25f),contourRingAlpha(ring,3.75f),.0001f)
        }
    }
}
