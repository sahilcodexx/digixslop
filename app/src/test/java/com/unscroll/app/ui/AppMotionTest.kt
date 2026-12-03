@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMotionTest {
    @Test fun layoutSettlesWithoutOvershootingItsBounds() {
        val animation=TargetBasedAnimation(AppMotion.defaultSpatialSpec<Float>(),Float.VectorConverter,0f,1f)
        val frames=(0..340 step 10).map { animation.getValueFromNanos(it*1_000_000L) }
        assertEquals(0f,frames.first(),0f)
        assertEquals(1f,frames.last(),0f)
        assertTrue(frames.all { it in 0f..1f })
        assertTrue(frames.zipWithNext().all { (a,b) -> b>=a })
        assertTrue(animation.getValueFromNanos(170_000_000L)>.9f)
        assertEquals(340_000_000L,animation.durationNanos)
    }

    @Test fun pressReleasesWithASmallBoundedBounce() {
        val animation=TargetBasedAnimation(AppMotion.release,Float.VectorConverter,.97f,1f)
        val frames=(0..300 step 5).map { animation.getValueFromNanos(it*1_000_000L) }
        assertTrue(frames.max()>1f)
        assertTrue(frames.all { it in .97f..1.005f })
        assertEquals(1f,frames.last(),0f)
        assertEquals(150,AppMotion.press.durationMillis)
    }

    @Test fun chartStaggerIsBoundedAndDoesNotDelayLiveUpdates() {
        listOf(1,7,24).forEach { count ->
            val delays=(0 until count).map { AppMotion.chartBarSpec(it,count,true).delay }
            assertEquals(0,delays.first())
            assertEquals(if(count==1) 0 else 120,delays.last())
            assertTrue(delays.zipWithNext().all { (a,b) -> b>=a })
            assertEquals(0,AppMotion.chartBarSpec(count-1,count,false).delay)
            assertEquals(340,AppMotion.chartBarSpec(count-1,count,true).durationMillis)
        }
    }
}
