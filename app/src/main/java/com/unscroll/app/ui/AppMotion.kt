@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.unit.IntSize

// Material owns interaction physics; layout height uses damped spring to prevent button/FAQ overshoot.
internal object AppMotion : MotionScheme by MotionScheme.expressive() {
    private val settle = CubicBezierEasing(.22f, 1f, .36f, 1f)
    val press get() = fastSpatialSpec<Float>()
    val release get() = defaultSpatialSpec<Float>()
    val heightSettle get() = spring<IntSize>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    fun chartBarSpec(index: Int, count: Int, entering: Boolean): TweenSpec<Float> = tween(
        340, delayMillis=if(entering) index*120/(count-1).coerceAtLeast(1) else 0, easing=settle
    )
}
