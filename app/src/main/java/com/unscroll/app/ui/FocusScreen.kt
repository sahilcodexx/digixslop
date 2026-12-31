@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.unscroll.app.ui

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.domain.durationLabel
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter

@Composable internal fun FocusScreen(model: UnscrollViewModel) {
    val context = LocalContext.current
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
    ScreenColumn {
        ContentPanel(color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (active) "One thing at a time." else "A little time for you.", style = MaterialTheme.typography.headlineMedium)
                    Text(if (active) if (clock.running) "Focusing" else "Paused" else "Choose your quiet time", style = MaterialTheme.typography.bodyMedium)
                }
                Flower(Modifier.size(76.dp, 88.dp), active = active && clock.running)
            }
            val focusEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(active, transitionSpec = {
                fadeIn(focusEffects).togetherWith(fadeOut(focusEffects)).using(null)
            }, label = "Focus session state") { sessionActive ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (sessionActive) {
                        Text("%02d:%02d".format(remaining / 60_000, (remaining / 1000) % 60), style = MaterialTheme.typography.displayLarge,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), textAlign = TextAlign.Center)
                        Button(colors = cardButtonColors(), elevation = null, shapes = ButtonDefaults.shapes(), onClick = model::toggleFocus, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            AnimatedContent(clock.running, transitionSpec = { fadeIn(focusEffects).togetherWith(fadeOut(focusEffects)) }, label = "Focus action") { running ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                                    Spacer(Modifier.width(8.dp)); Text(if (running) "Pause session" else "Resume session")
                                }
                            }
                        }
                        TextButton(colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current), onClick = { model.finishFocus(false) }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("End session") }
                    } else {
                        Box(Modifier.padding(vertical = 16.dp)) {
                            MinuteStepper(minutes, 5..120, 5, "focus duration", { minutes = it }, display = minutes.toString(), unit = "minutes", valueStyle = MaterialTheme.typography.displayLarge)
                        }
                        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25, 50, 90).forEach { value -> ChoicePill("$value min", minutes == value, { minutes = value }, Modifier.weight(1f)) }
                        }
                        Button(colors = cardButtonColors(), elevation = null, shapes = ButtonDefaults.shapes(), onClick = { model.startFocus(minutes) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Begin focus")
                        }
                    }
                }
            }
        }
        preferences?.let { p ->
            ContentPanel {
                Text(if (p.focusApps.isEmpty()) "Timer only" else "${p.focusApps.size} focus apps selected", style = MaterialTheme.typography.titleMedium)
                TextButton(enabled = !active, onClick = { choosingApps = true }) { Text("Choose focus apps") }
                if (p.focusApps.isNotEmpty() && !blockingEnabled()) Text("Enable blocking in Limits.", style = MaterialTheme.typography.bodySmall)
                if (active) Text("End session to edit apps.", style = MaterialTheme.typography.bodySmall)
            }
            ContentPanel {
                Text("Scheduled focus", style = MaterialTheme.typography.titleLarge)
                PreferenceSwitch("Recurring quiet block", "Automatically restrict focus apps on chosen days", p.focusScheduleEnabled) {
                    model.update(p.copy(focusScheduleEnabled = it))
                }
                if (p.focusScheduleEnabled) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DayOfWeek.entries.forEach { day ->
                            val bit = 1 shl (day.value - 1)
                            FilterChip(
                                selected = p.focusScheduleDays and bit != 0,
                                onClick = {
                                    val next = p.focusScheduleDays xor bit
                                    if (next != 0) model.update(p.copy(focusScheduleDays = next))
                                },
                                label = { Text(day.name.take(3).lowercase().replaceFirstChar(Char::uppercase)) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingTime = true }, modifier = Modifier.weight(1f)) {
                            Text("Start  ${"%02d:%02d".format(p.focusScheduleStart / 60, p.focusScheduleStart % 60)}")
                        }
                        OutlinedButton(onClick = { editingTime = false }, modifier = Modifier.weight(1f)) {
                            Text("End  ${"%02d:%02d".format(p.focusScheduleEnd / 60, p.focusScheduleEnd % 60)}")
                        }
                    }
                    if (p.focusApps.isEmpty()) Text("Pick focus apps above first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        InfoDisclosure("About focus sessions", "Your timer continues outside digixslop. Selected apps are blocked while the timer or schedule runs; pausing releases the manual focus restriction. Other limits still apply. Optional completion reminders are in Settings.")
        SectionTitle("Time well spent")
        if (history.isEmpty()) ContentPanel {
            Text("Your first moment awaits", style = MaterialTheme.typography.titleMedium)
            Text("Finish a session to start your history.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (history.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
            Column {
                history.take(10).forEach { session ->
                    ListItem(
                        headlineContent = { Text(session.label) },
                        supportingContent = { Text(java.time.Instant.ofEpochMilli(session.endedAt).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))) },
                        trailingContent = { Text(durationLabel(session.durationMs)) },
                        leadingContent = { Icon(Icons.Rounded.CheckCircle, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }
        }
    }
    if (choosingApps) preferences?.let { p ->
        AppSelectionSheet(apps, p.focusApps, { choosingApps = false }) { model.update(p.copy(focusApps = it)); choosingApps = false }
    }
    editingTime?.let { isStart ->
        preferences?.let { p ->
            val current = if (isStart) p.focusScheduleStart else p.focusScheduleEnd
            var timeError by remember { mutableStateOf<String?>(null) }
            val state = rememberTimePickerState(
                initialHour = current / 60,
                initialMinute = current % 60,
                is24Hour = android.text.format.DateFormat.is24HourFormat(context)
            )
            AlertDialog(
                onDismissRequest = { editingTime = null },
                title = { Text(if (isStart) "Focus start" else "Focus end") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { TimeInput(state); timeError?.let { Text(it, color = MaterialTheme.colorScheme.error) } } },
                confirmButton = {
                    TextButton(onClick = {
                        val value = state.hour * 60 + state.minute
                        if (value == (if (isStart) p.focusScheduleEnd else p.focusScheduleStart)) {
                            timeError = "Choose different start and end times."
                        } else {
                            model.update(if (isStart) p.copy(focusScheduleStart = value) else p.copy(focusScheduleEnd = value))
                            editingTime = null
                        }
                    }) { Text("Save time") }
                },
                dismissButton = { TextButton(onClick = { editingTime = null }) { Text("Cancel") } }
            )
        }
    }
}
