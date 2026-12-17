@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme

// Material owns interaction physics; chart entry keeps a bounded stagger.
internal object AppMotion : MotionScheme by MotionScheme.expressive() {
    private val settle = CubicBezierEasing(.22f, 1f, .36f, 1f)
    val press get() = fastSpatialSpec<Float>()
    val release get() = defaultSpatialSpec<Float>()

    fun chartBarSpec(index: Int, count: Int, entering: Boolean): TweenSpec<Float> = tween(
        340, delayMillis=if(entering) index*120/(count-1).coerceAtLeast(1) else 0, easing=settle
    )
}
