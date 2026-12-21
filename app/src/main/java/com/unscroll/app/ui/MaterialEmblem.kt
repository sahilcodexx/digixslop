@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Canonical Material silhouettes with a draw-only travelling contour pulse. */
@Composable internal fun MaterialEmblem(icon: ImageVector,modifier: Modifier=Modifier,step: Int=0) {
    val polygon=remember(step) {
        when(step) {
            0 -> MaterialShapes.Cookie7Sided
            1 -> MaterialShapes.Cookie6Sided
            2 -> MaterialShapes.Cookie4Sided
            else -> MaterialShapes.Cookie9Sided
        }
    }
    val outline=polygon.toPath()
    val shapeArrival=remember(step) { Animatable(0f) }
    val iconArrival=remember(step) { Animatable(0f) }
    val opacity=remember(step) { Animatable(0f) }
    val shapeMotion=MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val iconMotion=MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val fade=MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val direction=if(step%2==0) 1f else -1f
    LaunchedEffect(step) {
        launch { shapeArrival.animateTo(1f,shapeMotion) }
        launch { iconArrival.animateTo(1f,iconMotion) }
        launch { opacity.animateTo(1f,fade) }
    }
    val pulse=rememberInfiniteTransition(label="Contour wave")
    val phase=pulse.animateFloat(0f,4f,infiniteRepeatable(tween(2800,easing=LinearEasing),RepeatMode.Restart),label="Contour position")
    val colors=MaterialTheme.colorScheme
    val paper=when(step) {
        0 -> colors.primaryContainer
        1 -> colors.tertiaryContainer
        2 -> colors.secondaryContainer
        else -> colors.surfaceContainerHigh
    }
    val iconInk=when(step) {
        0 -> colors.onPrimaryContainer
        1 -> colors.onTertiaryContainer
        2 -> colors.onSecondaryContainer
        else -> colors.onSurface
    }
    val ink=lerp(paper,iconInk,.28f)
    Box(modifier,contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer {
            val remaining=1f-shapeArrival.value
            alpha=opacity.value.coerceIn(0f,1f)
            translationX=-direction*size.width*.22f*remaining
            scaleX=.94f+.06f*shapeArrival.value;scaleY=scaleX
            rotationZ=-direction*6f*remaining
        }) {
            val side=size.minDimension*.94f
            if(side<=0f) return@Canvas
            val path=outline
            withTransform({
                translate((size.width-side)/2,(size.height-side)/2)
                scale(side,side,pivot=Offset.Zero)
            }) {
                repeat(4) { index ->
                    scale(1f-index*.09f,pivot=Offset(.5f,.5f)) {
                        drawPath(path,ink.copy(alpha=contourRingAlpha(3-index,phase.value)),style=Stroke(1.dp.toPx()/side))
                    }
                }
                scale(.57f,pivot=Offset(.5f,.5f)) { drawPath(path,paper) }
            }
        }
        Icon(icon,null,Modifier.fillMaxSize(.24f).graphicsLayer {
            alpha=opacity.value.coerceIn(0f,1f)
            translationX=direction*size.width*.9f*(1f-iconArrival.value)
            scaleX=.9f+.1f*iconArrival.value;scaleY=scaleX
        },tint=iconInk)
    }
}

/** Crossfade adjacent rings, with the same brightness at the cycle boundary. */
internal fun contourRingAlpha(index: Int,phase: Float): Float {
    require(index in 0..3 && phase.isFinite())
    val position=((phase%4f)+4f)%4f
    val delta=kotlin.math.abs(position-index)
    val distance=minOf(delta,4f-delta)
    val strength=(1f-distance).coerceIn(0f,1f)
    val eased=strength*strength*(3f-2f*strength)
    return .16f+.52f*eased
}
