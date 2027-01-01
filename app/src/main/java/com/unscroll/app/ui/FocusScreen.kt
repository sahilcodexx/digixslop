@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.domain.daysMaskToSet
import com.unscroll.app.domain.durationLabel
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val calendarWeekDays = listOf(
    DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY
)

@Composable internal fun FocusScreen(model: UnscrollViewModel) {
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val apps by model.installed.collectAsStateWithLifecycle()
    var choosingApps by rememberSaveable { mutableStateOf(false) }
    var editingTime by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val clock by model.clock.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(clock) { now = SystemClock.elapsedRealtime(); while (clock.running) { delay(1000); now = SystemClock.elapsedRealtime() } }
    val remaining = clock.remaining(now, model.boot)
    LaunchedEffect(remaining, clock.running) { if (clock.running && remaining == 0L) model.finishFocus(true) }
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    val active = clock.remainingMs > 0
    val heroInk = featureContentColor(MaterialTheme.colorScheme, MaterialTheme.colorScheme.secondaryContainer)
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val todayFocusMs = remember(history, today) {
        history.filter { it.completed && Instant.ofEpochMilli(it.endedAt).atZone(zone).toLocalDate() == today }
            .sumOf { it.durationMs }
    }

    ScreenColumn {
        ContentPanel(color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = heroInk.copy(alpha = 0.10f), shape = CircleShape) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(if (active && clock.running) heroInk else heroInk.copy(alpha = 0.45f)))
                            Text(
                                when {
                                    active && clock.running -> "Focusing"
                                    active -> "Paused"
                                    else -> "Ready"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = heroInk
                            )
                        }
                    }
                    Text(if (active) "One thing at a time." else "Make time to focus.", style = MaterialTheme.typography.headlineMedium, color = heroInk)
                }
                Flower(Modifier.size(68.dp, 80.dp), active = active && clock.running)
            }

            val focusEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(active, transitionSpec = {
                fadeIn(focusEffects).togetherWith(fadeOut(focusEffects)).using(null)
            }, label = "Focus session state") { sessionActive ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (sessionActive) {
                        val total = clock.totalMs.coerceAtLeast(1L)
                        val progress = ((total - remaining).toFloat() / total).coerceIn(0f, 1f)
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "%02d:%02d".format(remaining / 60_000, (remaining / 1000) % 60),
                                style = MaterialTheme.typography.displayLarge,
                                color = heroInk,
                                textAlign = TextAlign.Center
                            )
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(heroInk.copy(alpha = 0.14f))) {
                                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(heroInk))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                colors = cardButtonColors(),
                                elevation = null,
                                shapes = ButtonDefaults.shapes(),
                                onClick = model::toggleFocus,
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            ) {
                                AnimatedContent(clock.running, transitionSpec = { fadeIn(focusEffects).togetherWith(fadeOut(focusEffects)) }, label = "Focus action") { running ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (running) "Pause" else "Resume")
                                    }
                                }
                            }
                            Button(
                                onClick = { model.finishFocus(false) },
                                elevation = null,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.buttonColors(containerColor = heroInk.copy(alpha = 0.12f), contentColor = heroInk),
                                contentPadding = PaddingValues(horizontal = 22.dp),
                                modifier = Modifier.heightIn(min = 52.dp).semantics { contentDescription = "End session" }
                            ) {
                                Text("End", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    } else {
                        MinuteStepper(minutes, 5..120, 5, "focus duration", { minutes = it }, display = minutes.toString(), unit = "minutes", valueStyle = MaterialTheme.typography.displayLarge)
                        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25, 50, 90).forEach { value -> ChoicePill("$value min", minutes == value, { minutes = value }, Modifier.weight(1f)) }
                        }
                        Button(
                            colors = cardButtonColors(),
                            elevation = null,
                            shapes = ButtonDefaults.shapes(),
                            onClick = { model.startFocus(minutes) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Begin focus")
                        }
                    }
                }
            }
        }

        preferences?.let { p ->
            ContentPanel {
                // Focus apps row
                val subtitle = when {
                    active && p.focusApps.isEmpty() -> "Timer only · end to edit"
                    active -> "${p.focusApps.size} apps · end to edit"
                    p.focusApps.isEmpty() -> "Timer only"
                    else -> "${p.focusApps.size} apps selected"
                }
                Row(
                    Modifier.fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(enabled = !active) { choosingApps = true }
                        .alpha(if (active) 0.72f else 1f)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (p.focusApps.isEmpty()) {
                        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Apps, null, Modifier.size(20.dp), tint = heroInk) }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                            p.focusApps.take(3).forEach { pkg ->
                                val label = apps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                                AppIcon(pkg, label, size = 34.dp)
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Focus apps", style = MaterialTheme.typography.titleMedium)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        if (active) Icons.Rounded.Lock else Icons.Rounded.ChevronRight,
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (p.focusApps.isNotEmpty() && !blockingEnabled()) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Info, null, Modifier.size(18.dp))
                            Text("Enable blocking in Limits to lock these apps.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Schedule row
                val selectedDays = daysMaskToSet(p.focusScheduleDays)
                val scheduleSub = if (p.focusScheduleEnabled) {
                    "${"%02d:%02d".format(p.focusScheduleStart / 60, p.focusScheduleStart % 60)} – ${"%02d:%02d".format(p.focusScheduleEnd / 60, p.focusScheduleEnd % 60)} · ${selectedDays.size}d"
                } else "Off"
                PreferenceSwitch("Schedule", scheduleSub, p.focusScheduleEnabled) {
                    model.update(p.copy(focusScheduleEnabled = it))
                }
                AnimatedVisibility(
                    visible = p.focusScheduleEnabled,
                    enter = expandVertically(AppMotion.heightSettle, expandFrom = Alignment.Top) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = shrinkVertically(AppMotion.heightSettle, shrinkTowards = Alignment.Top) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            calendarWeekDays.forEach { day ->
                                val bit = 1 shl (day.value - 1)
                                val on = p.focusScheduleDays and bit != 0
                                ToggleButton(
                                    checked = on,
                                    onCheckedChange = {
                                        val next = p.focusScheduleDays xor bit
                                        if (next != 0) model.update(p.copy(focusScheduleDays = next))
                                    },
                                    shapes = ToggleButtonDefaults.shapes(),
                                    elevation = null,
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ToggleButtonDefaults.toggleButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        checkedContainerColor = MaterialTheme.colorScheme.onSurface,
                                        checkedContentColor = MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier.weight(1f).height(40.dp).semantics { contentDescription = day.name.lowercase().replaceFirstChar(Char::uppercase) }
                                ) {
                                    Text(day.name.take(1), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { editingTime = true },
                                elevation = null,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                            ) {
                                Text("%02d:%02d".format(p.focusScheduleStart / 60, p.focusScheduleStart % 60), style = MaterialTheme.typography.titleMedium)
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            FilledTonalButton(
                                onClick = { editingTime = false },
                                elevation = null,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                            ) {
                                Text("%02d:%02d".format(p.focusScheduleEnd / 60, p.focusScheduleEnd % 60), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        if (p.focusApps.isEmpty()) {
                            Text("Choose focus apps above to activate.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("History", style = MaterialTheme.typography.titleLarge)
            if (todayFocusMs > 0L) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                Text("${durationLabel(todayFocusMs)} today", style = MaterialTheme.typography.labelMedium, color = heroInk, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
            }
        }
        if (history.isEmpty()) ContentPanel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Timer, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Column {
                    Text("No sessions yet", style = MaterialTheme.typography.titleMedium)
                    Text("Finish a session to log it here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (history.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
            Column {
                history.take(10).forEach { session ->
                    ListItem(
                        headlineContent = { Text(session.label, style = MaterialTheme.typography.titleMedium) },
                        supportingContent = { Text(Instant.ofEpochMilli(session.endedAt).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM, HH:mm")), style = MaterialTheme.typography.bodySmall) },
                        trailingContent = { Text(durationLabel(session.durationMs), style = MaterialTheme.typography.titleMedium) },
                        leadingContent = {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(36.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp), tint = heroInk) }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }
        }

        InfoDisclosure("About focus", "Timer runs outside digixslop. Selected apps lock while a session or schedule is active; pausing releases the manual lock.")
    }

    if (choosingApps) preferences?.let { p ->
        AppSelectionSheet(apps, p.focusApps, { choosingApps = false }) { model.update(p.copy(focusApps = it)); choosingApps = false }
    }
    editingTime?.let { isStart ->
        preferences?.let { p ->
            TimeChoiceDialog(
                title = if (isStart) "Focus start" else "Focus end",
                initialMinutes = if (isStart) p.focusScheduleStart else p.focusScheduleEnd,
                otherMinutes = if (isStart) p.focusScheduleEnd else p.focusScheduleStart,
                sameError = "Choose different start and end times.",
                onDismiss = { editingTime = null },
                onSave = { value ->
                    model.update(if (isStart) p.copy(focusScheduleStart = value) else p.copy(focusScheduleEnd = value))
                    editingTime = null
                }
            )
        }
    }
}
