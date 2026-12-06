@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme

// Aro's hand-tuned curves, shared through Material so native controls move together.
internal object AppMotion : MotionScheme {
    private val settle = CubicBezierEasing(.22f, 1f, .36f, 1f)
    private val easeOut = CubicBezierEasing(0f, 0f, .2f, 1f)
    private val easeInOut = CubicBezierEasing(.4f, 0f, .2f, 1f)
    private val outBack = CubicBezierEasing(.34f, 1.56f, .64f, 1f)

    override fun <T> defaultSpatialSpec(): TweenSpec<T> = tween(180, easing=settle)
    override fun <T> fastSpatialSpec(): TweenSpec<T> = tween(150, easing=settle)
    override fun <T> slowSpatialSpec(): TweenSpec<T> = tween(320, easing=settle)
    override fun <T> defaultEffectsSpec(): TweenSpec<T> = tween(150, easing=easeOut)
    override fun <T> fastEffectsSpec(): TweenSpec<T> = tween(150, easing=easeOut)
    override fun <T> slowEffectsSpec(): TweenSpec<T> = tween(300, easing=easeOut)

    val press: TweenSpec<Float> = tween(70, easing=easeInOut)
    val release: TweenSpec<Float> = tween(180, easing=outBack)

    fun chartBarSpec(index: Int, count: Int, entering: Boolean): TweenSpec<Float> = tween(
        340, delayMillis=if(entering) index*120/(count-1).coerceAtLeast(1) else 0, easing=settle
    )
}
