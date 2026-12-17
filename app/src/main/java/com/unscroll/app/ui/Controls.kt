@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unscroll.app.domain.durationLabel

internal val LocalContentTopPadding = staticCompositionLocalOf { 8.dp }
internal val LocalContentBottomPadding = staticCompositionLocalOf { 24.dp }

@Composable internal fun ContentPanel(
    modifier: Modifier=Modifier,
    color: Color=MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(modifier=modifier.fillMaxWidth().animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),color=color,shape=MaterialTheme.shapes.large,tonalElevation=0.dp,shadowElevation=0.dp) {
        Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
    }
}

@Composable internal fun ChoicePill(label: String,selected: Boolean,onClick: () -> Unit,modifier: Modifier=Modifier) {
    val source=remember { MutableInteractionSource() }
    val scale=pressScale(source)
    val face by animateColorAsState(if(selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.motionScheme.fastEffectsSpec(),label="Choice fill")
    val ink by animateColorAsState(if(selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
        MaterialTheme.motionScheme.fastEffectsSpec(),label="Choice label")
    Surface(selected=selected,onClick=onClick,interactionSource=source,
        modifier=modifier.heightIn(min=48.dp).graphicsLayer { scaleX=scale.value; scaleY=scale.value }
            .semantics { role=Role.RadioButton },shape=CircleShape,tonalElevation=0.dp,shadowElevation=0.dp,
        color=face,contentColor=ink) {
        Box(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=12.dp,vertical=10.dp),contentAlignment=Alignment.Center) {
            Text(label,style=MaterialTheme.typography.labelLarge.copy(fontFeatureSettings="tnum"),textAlign=TextAlign.Center,
                fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

@Composable internal fun MinuteStepper(
    minutes: Int,range: IntRange,step: Int,label: String,onChange: (Int)->Unit,
    display: String=goalDurationLabel(minutes),unit: String="per day",
    valueStyle: TextStyle=MaterialTheme.typography.displaySmall
) {
    val effects=MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val sizeMotion=MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val valueMotion=MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            FilledIconButton(onClick={onChange((minutes-step).coerceIn(range))},enabled=minutes>range.first,modifier=Modifier.size(48.dp),
                colors=IconButtonDefaults.filledIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer,contentColor=MaterialTheme.colorScheme.onSurface)) {
                Icon(Icons.Rounded.Remove,"Decrease $label by $step minutes")
            }
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center) {
                AnimatedContent(targetState=minutes to display,contentAlignment=Alignment.Center,transitionSpec={
                    val direction=if(targetState.first>initialState.first) 1 else -1
                    (fadeIn(effects)+slideInVertically(valueMotion) { direction*it/4 })
                        .togetherWith(fadeOut(effects)+slideOutVertically(valueMotion) { -direction*it/4 })
                        .using(SizeTransform(sizeAnimationSpec={_,_ -> sizeMotion}))
                },label="Duration change") { value -> Text(value.second,style=valueStyle,textAlign=TextAlign.Center) }
            }
            FilledIconButton(onClick={onChange((minutes+step).coerceIn(range))},enabled=minutes<range.last,modifier=Modifier.size(48.dp),
                colors=IconButtonDefaults.filledIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer,contentColor=MaterialTheme.colorScheme.onSurface)) {
                Icon(Icons.Rounded.Add,"Increase $label by $step minutes")
            }
        }
        Text(unit,style=MaterialTheme.typography.bodyMedium,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
    }
}

internal fun goalDurationLabel(minutes: Int): String = durationLabel(minutes*60_000L).removeSuffix(" 0m")

@Composable internal fun SettingsLink(title: String,icon: ImageVector,onClick: () -> Unit,subtitle: String?=null,enabled: Boolean=true) {
    Surface(onClick=onClick,enabled=enabled,color=Color.Transparent,shape=MaterialTheme.shapes.small) {
        Row(Modifier.fillMaxWidth().heightIn(min=60.dp).padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            Icon(icon,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Text(title,style=MaterialTheme.typography.titleMedium)
                subtitle?.let { Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Icon(Icons.Rounded.ChevronRight,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable internal fun PreferenceSwitch(title: String,subtitle: String,value: Boolean,change: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).toggleable(value=value,role=Role.Switch,onValueChange=change).padding(vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(title,style=MaterialTheme.typography.titleMedium)
            Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked=value,onCheckedChange=null,colors=flatSwitchColors())
    }
}

@Composable internal fun flatTextFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor=MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor=MaterialTheme.colorScheme.surfaceContainer,
    focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent,
    disabledIndicatorColor=Color.Transparent
)

@Composable internal fun flatSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor=MaterialTheme.colorScheme.primaryContainer,checkedThumbColor=MaterialTheme.colorScheme.onPrimaryContainer,
    checkedBorderColor=Color.Transparent,uncheckedBorderColor=Color.Transparent,
    uncheckedTrackColor=MaterialTheme.colorScheme.surfaceContainerHighest,uncheckedThumbColor=MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable internal fun flatCardElevation() = CardDefaults.cardElevation(
    defaultElevation=0.dp,pressedElevation=0.dp,focusedElevation=0.dp,
    hoveredElevation=0.dp,draggedElevation=0.dp,disabledElevation=0.dp
)

@Composable internal fun pressScale(source: MutableInteractionSource): State<Float> {
    val pressed by source.collectIsPressedAsState()
    return animateFloatAsState(if(pressed) .97f else 1f,
        animationSpec=if(pressed) AppMotion.press else AppMotion.release,label="Press response")
}

@Composable internal fun InfoDisclosure(title: String,body: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val effects=MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial=MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val angle by animateFloatAsState(if(expanded) 180f else 0f,MaterialTheme.motionScheme.fastSpatialSpec(),label="Disclosure arrow")
    Surface(color=MaterialTheme.colorScheme.surfaceContainer,shape=MaterialTheme.shapes.large) {
        Column {
            Surface(onClick={expanded=!expanded},color=Color.Transparent,
                modifier=Modifier.semantics { stateDescription=if(expanded) "Expanded" else "Collapsed" }) {
                Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    Icon(Icons.Rounded.ExpandMore,null,Modifier.size(22.dp).graphicsLayer { rotationZ=angle })
                }
            }
            AnimatedVisibility(expanded,enter=expandVertically(spatial)+fadeIn(effects),exit=shrinkVertically(spatial)+fadeOut(effects)) {
                Text(body,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier=Modifier.fillMaxWidth().padding(start=20.dp,end=20.dp,bottom=20.dp))
            }
        }
    }
}

internal fun goalStatusLabel(remainingMs: Long): String = when {
    remainingMs<=0 -> "Daily goal reached"
    remainingMs<60_000 -> "<1m left today"
    else -> "${durationLabel(remainingMs)} left today"
}
