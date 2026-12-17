@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMotionTest {
    @Test fun spatialMotionKeepsVelocityWhenRetargeted() {
        val spec=AppMotion.defaultSpatialSpec<Float>()
        assertTrue(spec is androidx.compose.animation.core.SpringSpec<*>)
        val first=TargetBasedAnimation(spec,Float.VectorConverter,0f,1f)
        val at=60_000_000L
        val value=first.getValueFromNanos(at)
        val velocity=first.getVelocityVectorFromNanos(at)
        val reverse=TargetBasedAnimation(spec,Float.VectorConverter,value,0f,velocity)
        assertEquals(value,reverse.getValueFromNanos(0),.0001f)
        assertEquals(velocity.value,reverse.getVelocityVectorFromNanos(0).value,.0001f)
        assertEquals(0f,reverse.getValueFromNanos(reverse.durationNanos),.0001f)
    }

    @Test fun pressReleaseSettlesAtTheCorrectScale() {
        val animation=TargetBasedAnimation(AppMotion.release,Float.VectorConverter,.97f,1f)
        val frames=(0..60).map { animation.getValueFromNanos(animation.durationNanos*it/60) }
        assertTrue(frames.all { it.isFinite() && it in .94f..1.03f })
        assertEquals(1f,frames.last(),.0001f)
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
