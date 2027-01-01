@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unscroll.app.domain.durationLabel

internal fun usageFractions(values: List<Long>): List<Float> {
    val peak=(values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    return values.map { it.coerceAtLeast(0L).toFloat()/peak }
}

internal fun chartAxisLabel(durationMs: Long): String = when {
    durationMs<=0 -> "0"
    durationMs<1000 -> "<1s"
    durationMs<60_000 -> "${durationMs/1000}s"
    else -> durationLabel(durationMs)
}

@Composable internal fun UsageChart(
    values: List<Long>,
    labels: List<String>,
    summary: String,
    selectedIndex: Int?=null,
    onSelect: ((Int)->Unit)?=null,
    goalMs: Long?=null,
    iconPackages: List<String>?=null
) {
    val rawPeak=(values.maxOrNull() ?: 0L).coerceAtLeast(0L)
    val scalePeak=if(goalMs!=null && goalMs>0L && rawPeak>0L) maxOf(rawPeak,goalMs) else rawPeak
    val denom=scalePeak.coerceAtLeast(1L)
    val fractions=values.map { it.coerceAtLeast(0L).toFloat()/denom }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered=true }
    val reveal=updateTransition(entered,label="Chart reveal")
    val heights=fractions.mapIndexed { index,value -> key(index) {
        reveal.animateFloat(transitionSpec={ AppMotion.chartBarSpec(index,fractions.size,!initialState && targetState) },
            label="Usage bar $index") { visible -> if(visible) value else 0f }
    } }
    val bar=MaterialTheme.colorScheme.tertiaryContainer
    val peakColor=MaterialTheme.colorScheme.tertiary
    val goalColor=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.55f)
    val hourly=values.size==24 && labels.size==5
    Row(Modifier.fillMaxWidth().semantics { contentDescription=summary },horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(rawPeak<=0L) Box(Modifier.fillMaxWidth().height(112.dp),contentAlignment=Alignment.Center) {
                Text("No activity recorded",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            } else Canvas(Modifier.fillMaxWidth().height(112.dp).then(
                if(onSelect==null) Modifier else Modifier.pointerInput(values.size,onSelect) {
                    detectTapGestures { point ->
                        val slot=size.width/values.size.coerceAtLeast(1)
                        onSelect((point.x/slot).toInt().coerceIn(values.indices))
                    }
                }
            )) {
                val slot=size.width/heights.size.coerceAtLeast(1)
                val width=minOf(slot*.68f,28.dp.toPx())
                heights.forEachIndexed { index,heightState ->
                    val fraction=heightState.value.coerceIn(0f,1f)
                    if(fraction>0f) {
                        val height=(fraction*size.height).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(if(index==selectedIndex) peakColor else bar,
                            Offset(index*slot+(slot-width)/2,size.height-height),Size(width,height),CornerRadius(width/2))
                    }
                }
                if(goalMs!=null && goalMs>0L && scalePeak>0L) {
                    val y=(size.height*(1f-(goalMs.toFloat()/scalePeak))).coerceIn(0f,size.height)
                    drawLine(goalColor,Offset(0f,y),Offset(size.width,y),strokeWidth=1.5.dp.toPx(),
                        pathEffect=PathEffect.dashPathEffect(floatArrayOf(8f,8f),0f))
                }
            }
            if(iconPackages!=null && iconPackages.size==values.size) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Start) {
                    iconPackages.forEachIndexed { index,pkg ->
                        Box(Modifier.weight(1f).then(if(onSelect!=null) Modifier.clickable { onSelect(index) } else Modifier).padding(vertical=2.dp),contentAlignment=Alignment.Center) {
                            AppIcon(pkg,labels.getOrElse(index) { "" },size=26.dp)
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=if(hourly) Arrangement.SpaceBetween else Arrangement.Start) {
                    labels.forEach { label ->
                        Text(label,modifier=if(hourly) Modifier else Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,
                            color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=if(hourly) TextAlign.Start else TextAlign.Center)
                    }
                }
            }
        }
        if(rawPeak>0L) Column(Modifier.height(112.dp).widthIn(min=28.dp),verticalArrangement=Arrangement.SpaceBetween,horizontalAlignment=Alignment.End) {
            listOf(chartAxisLabel(scalePeak),if(scalePeak>=2000) chartAxisLabel(scalePeak/2) else "", "0").forEach { label ->
                Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
