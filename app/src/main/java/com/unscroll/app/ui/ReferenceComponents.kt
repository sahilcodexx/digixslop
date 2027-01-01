@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable internal fun CircleArrow(label: String, onClick: () -> Unit) {
    FilledIconButton(shapes=IconButtonDefaults.shapes(),onClick=onClick,modifier=Modifier.size(48.dp).semantics { contentDescription=label },
        colors=IconButtonDefaults.filledIconButtonColors(containerColor=MaterialTheme.colorScheme.onSurface,contentColor=MaterialTheme.colorScheme.surface)) {
        Icon(Icons.Rounded.NorthEast,null,Modifier.size(22.dp))
    }
}

@Composable internal fun GoalHero(
    goal: String,
    onClick: () -> Unit,
    progress: Float? = null,
    screenTimeLabel: String? = null,
    statusLabel: String? = null
) {
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val heroInk=MaterialTheme.colorScheme.onTertiaryContainer
    val animatedProgress by animateFloatAsState(
        targetValue=(progress ?: 0f).coerceIn(0f,1f),
        animationSpec=MaterialTheme.motionScheme.defaultSpatialSpec(),
        label="Goal progress"
    )
    val effects=MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val slide=MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    Card(elevation=flatCardElevation(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.tertiaryContainer),shape=MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMM")),style=MaterialTheme.typography.bodySmall,color=heroInk.copy(alpha=.8f))
                    if(screenTimeLabel!=null) {
                        AnimatedContent(screenTimeLabel,transitionSpec={
                            (fadeIn(effects)+slideInVertically(slide) { it/4 })
                                .togetherWith(fadeOut(effects)+slideOutVertically(slide) { -it/4 })
                        },label="Today screen time") { value ->
                            Text(value,style=MaterialTheme.typography.displayMedium,color=heroInk,maxLines=1)
                        }
                        if(statusLabel!=null) Surface(color=heroInk.copy(alpha=.12f),shape=CircleShape) {
                            Text(statusLabel,style=MaterialTheme.typography.labelMedium,color=heroInk,modifier=Modifier.padding(horizontal=10.dp,vertical=4.dp))
                        }
                    } else {
                        Text("Less scrolling.\nMore living.",style=MaterialTheme.typography.headlineMedium,color=heroInk)
                    }
                    if(progress!=null) Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(heroInk.copy(alpha=.14f))) {
                        Box(Modifier.fillMaxWidth(animatedProgress).fillMaxHeight().clip(CircleShape).background(heroInk))
                    }
                }
                Buddy(Modifier.width(92.dp).height(132.dp).padding(2.dp),Color(0xFF30B4DB),active=pressed)
            }
            Button(
                onClick=onClick,
                interactionSource=source,
                elevation=null,
                shapes=ButtonDefaults.shapes(),
                contentPadding=PaddingValues(start=18.dp,end=5.dp,top=5.dp,bottom=5.dp),
                colors=ButtonDefaults.buttonColors(
                    containerColor=heroInk.copy(alpha=.10f),
                    contentColor=heroInk
                ),
                modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)
            ) {
                Text("$goal daily goal",Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
                ArrowMark()
            }
        }
    }
}

@Composable internal fun ActionTile(title: String, detail: String, color: Color, onClick: () -> Unit, modifier: Modifier=Modifier, flower: Boolean=false) {
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Card(elevation=flatCardElevation(),onClick=onClick,interactionSource=source,
        modifier=modifier,
        shape=MaterialTheme.shapes.large,colors=CardDefaults.cardColors(containerColor=color,contentColor=featureContentColor(MaterialTheme.colorScheme,color))) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(title,style=MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().height(94.dp),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    if(flower) Flower(Modifier.widthIn(max=80.dp).fillMaxWidth().height(94.dp),active=pressed)
                    else Buddy(Modifier.widthIn(max=72.dp).fillMaxWidth().height(94.dp),LocalContentColor.current.copy(alpha=.20f),active=pressed)
                }
                ArrowMark()
            }
            Text(detail,style=MaterialTheme.typography.labelMedium)
        }
    }
}

/** Small vector mascot: decorative, follows the card palette, and never holds UI text. */
@Composable internal fun Buddy(modifier: Modifier=Modifier, color: Color=MaterialTheme.colorScheme.primaryContainer,active: Boolean=false) {
    val ink=LocalContentColor.current
    val tilt=remember { Animatable(-4f) }
    val settle=AppMotion.release
    LaunchedEffect(active) { tilt.animateTo(if(active) -7f else 0f,settle) }
    Canvas(modifier.graphicsLayer { rotationZ=tilt.value; transformOrigin=TransformOrigin(.5f,.85f) }) { drawBuddy(color,ink) }
}

internal fun DrawScope.drawBuddy(color: Color,ink: Color) {
    withTransform({ scale(size.width/120f,size.height/170f,pivot=Offset.Zero) }) {
        val outline=Stroke(1.6f)
        val body=Path().apply {
            moveTo(60f,18f)
            cubicTo(70f,47f,81f,43f,106f,32f)
            cubicTo(92f,57f,95f,63f,118f,71f)
            cubicTo(91f,76f,88f,91f,105f,111f)
            cubicTo(80f,101f,73f,105f,69f,129f)
            cubicTo(59f,107f,49f,103f,29f,122f)
            cubicTo(36f,97f,29f,87f,5f,86f)
            cubicTo(28f,72f,33f,60f,15f,43f)
            cubicTo(44f,49f,53f,41f,60f,18f)
            close()
        }
        // Legs, shoes and waving arm sit behind the star.
        drawLine(ink,Offset(48f,112f),Offset(42f,151f),2f)
        drawLine(ink,Offset(72f,116f),Offset(78f,151f),2f)
        drawOval(color,Offset(26f,150f),androidx.compose.ui.geometry.Size(27f,11f))
        drawOval(ink,Offset(26f,150f),androidx.compose.ui.geometry.Size(27f,11f),style=outline)
        drawOval(color,Offset(69f,150f),androidx.compose.ui.geometry.Size(28f,11f))
        drawOval(ink,Offset(69f,150f),androidx.compose.ui.geometry.Size(28f,11f),style=outline)
        val arm=Path().apply { moveTo(26f,62f); cubicTo(4f,56f,4f,33f,12f,13f); moveTo(12f,13f); lineTo(9f,4f); moveTo(12f,13f); lineTo(15f,2f); moveTo(12f,13f); lineTo(20f,8f) }
        drawPath(arm,ink,style=outline)
        drawPath(body,color)
        drawPath(body,ink,style=outline)
        drawOval(Color.White,Offset(45f,54f),androidx.compose.ui.geometry.Size(16f,28f))
        drawOval(Color.White,Offset(68f,51f),androidx.compose.ui.geometry.Size(16f,28f))
        drawOval(Color(0xFF291C30),Offset(49f,59f),androidx.compose.ui.geometry.Size(8f,17f))
        drawOval(Color(0xFF291C30),Offset(72f,56f),androidx.compose.ui.geometry.Size(8f,17f))
        val smile=Path().apply { moveTo(51f,88f); quadraticTo(66f,103f,79f,85f) }
        drawPath(smile,ink,style=outline)
    }
}

@Composable internal fun PageBanner(title: String, subtitle: String, color: Color) {
    Card(elevation=flatCardElevation(),shape=MaterialTheme.shapes.extraLarge,colors=CardDefaults.cardColors(containerColor=color,contentColor=featureContentColor(MaterialTheme.colorScheme,color))) {
        Row(Modifier.fillMaxWidth().padding(20.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(title,style=MaterialTheme.typography.headlineMedium)
                Text(subtitle,style=MaterialTheme.typography.bodyMedium)
            }
            Buddy(Modifier.width(92.dp).height(136.dp).padding(4.dp),LocalContentColor.current.copy(alpha=.15f))
        }
    }
}

@Composable internal fun Flower(modifier: Modifier,active: Boolean=false) {
    val tilt=animateFloatAsState(if(active) 8f else 0f,MaterialTheme.motionScheme.slowSpatialSpec(),label="Flower response")
    val ink=LocalContentColor.current.copy(alpha=.45f)
    val paper=MaterialTheme.colorScheme.secondaryContainer
    Canvas(modifier.graphicsLayer { rotationZ=tilt.value }) { drawFlower(ink,paper) }
}

internal fun DrawScope.drawFlower(ink: Color,paper: Color) {
    withTransform({ scale(size.width/90f,size.height/110f,pivot=Offset.Zero) }) {
        val stroke=Stroke(1.4f)
        repeat(10) { petal ->
            withTransform({ rotate(petal*36f,pivot=Offset(40f,43f)) }) {
                drawOval(ink,Offset(33f,3f),androidx.compose.ui.geometry.Size(14f,30f),style=stroke)
            }
        }
        drawCircle(paper,19f,Offset(40f,43f))
        drawCircle(ink,19f,Offset(40f,43f),style=stroke)
        drawCircle(ink,1.5f,Offset(34f,40f))
        drawCircle(ink,1.5f,Offset(47f,40f))
        drawPath(Path().apply { moveTo(33f,47f); quadraticTo(40f,55f,48f,46f) },ink,style=stroke)
        drawPath(Path().apply { moveTo(40f,63f); quadraticTo(33f,79f,45f,100f) },ink,style=stroke)
        drawPath(Path().apply { moveTo(39f,79f); quadraticTo(10f,58f,14f,80f); quadraticTo(25f,92f,39f,79f); moveTo(40f,87f); quadraticTo(70f,64f,67f,85f); quadraticTo(55f,98f,40f,87f) },ink,style=stroke)
    }
}

@Composable internal fun ArrowMark() {
    Surface(color=LocalContentColor.current,contentColor=contrastingInk(LocalContentColor.current),shape=CircleShape,modifier=Modifier.size(48.dp)) {
        Box(contentAlignment=Alignment.Center) { Icon(Icons.Rounded.NorthEast,null,Modifier.size(22.dp)) }
    }
}
