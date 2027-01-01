@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.domain.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable internal fun InsightsScreen(model: UnscrollViewModel, available: Boolean, goal: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val daySnapshots by model.daySnapshots.collectAsStateWithLifecycle()
    val todaySnapshot by model.today.collectAsStateWithLifecycle()
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val oldestSaved by model.oldestSavedDay.collectAsStateWithLifecycle()
    val busy by model.busy.collectAsStateWithLifecycle()
    val darkCard = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val today = LocalDate.now()
    val currentWeekStart = weekStart(today)
    var selectedDayIso by rememberSaveable { mutableStateOf(today.toString()) }
    var weekStartIso by rememberSaveable { mutableStateOf(currentWeekStart.toString()) }
    val selectedDay = runCatching { LocalDate.parse(selectedDayIso) }.getOrDefault(today)
    val shownWeekStart = runCatching { LocalDate.parse(weekStartIso) }.getOrDefault(currentWeekStart)
    val canGoNext = shownWeekStart.plusDays(7) <= today
    val earliestAllowed = oldestSaved?.let { weekStart(it).minusDays(7) }
    val canGoPrev = earliestAllowed == null || shownWeekStart.isAfter(earliestAllowed)

    LaunchedEffect(shownWeekStart) { model.loadWeek(shownWeekStart) }

    val allDays = remember(daySnapshots, today, todaySnapshot) {
        daySnapshots + (today to todaySnapshot)
    }
    val selectedWeek = weekDates(shownWeekStart).map { day -> day to (allDays[day] ?: UsageSnapshot()) }
    val previousWeek = weekDates(shownWeekStart.minusDays(7)).map { day -> day to (allDays[day] ?: UsageSnapshot()) }
    val elapsedDays = selectedWeek.filter { !it.first.isAfter(today) }
    val recordedDays = elapsedDays.filter { it.second.available && it.second.historyAvailable }
    val average = if (recordedDays.isEmpty()) 0L else recordedDays.sumOf { it.second.totalMs } / recordedDays.size
    val goalMs = goal * 60_000L
    val daysUnderGoal = recordedDays.count { it.second.totalMs <= goalMs }
    val selectedSnapshot = allDays[selectedDay]
    val orderedApps = selectedSnapshot?.apps.orEmpty().sortedByDescending { it.durationMs }
    var chartMode by rememberSaveable { mutableStateOf("apps") }
    var selectedAppIndex by remember(selectedDayIso) { mutableStateOf<Int?>(null) }

    val titleFormat = DateTimeFormatter.ofPattern("d MMM")
    val weekLabel = "${selectedWeek.first().first.format(titleFormat)} – ${selectedWeek.last().first.format(titleFormat)}"

    PullToRefreshBox(isRefreshing = busy, onRefresh = { model.refresh(true) }) {
    ScreenColumn {
        PageBanner("A little perspective.", "Your week, one day at a time.", MaterialTheme.colorScheme.tertiaryContainer)
        if (!available) AccessCard() else {
            ContentPanel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = canGoPrev, onClick = {
                        val prevStart = shownWeekStart.minusDays(7)
                        weekStartIso = prevStart.toString()
                        selectedDayIso = prevStart.plusDays(6).toString()
                    }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous week") }
                    Text(weekLabel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    IconButton(enabled = canGoNext, onClick = {
                        val nextStart = shownWeekStart.plusDays(7)
                        weekStartIso = nextStart.toString()
                        val target = if (nextStart.plusDays(6).isAfter(today)) today else nextStart.plusDays(6)
                        selectedDayIso = target.toString()
                    }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next week") }
                }
                if (!canGoPrev && oldestSaved != null) {
                    Text("Oldest saved: ${oldestSaved!!.format(titleFormat)}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    selectedWeek.forEach { (date, snapshot) ->
                        val isFuture = date.isAfter(today)
                        val isSelected = date == selectedDay
                        val hasData = !isFuture && snapshot.available && snapshot.historyAvailable
                        Column(
                            Modifier.weight(1f).alpha(if (isFuture) 0.38f else 1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(date.format(DateTimeFormatter.ofPattern("EE")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Box(
                                Modifier.size(40.dp).clip(CircleShape)
                                    .background(if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (hasData) 0.6f else 0f))
                                    .semantics { role = Role.RadioButton; contentDescription = date.format(DateTimeFormatter.ofPattern("EEEE, d MMM")) }
                                    .clickable(enabled = !isFuture) { selectedDayIso = date.toString() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                val selectedHourly = selectedSnapshot?.hourly.orEmpty()
                val hasHourly = selectedHourly.any { it > 0L }
                if (hasHourly) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoicePill("Top apps", chartMode == "apps", { chartMode = "apps" }, Modifier.weight(1f))
                        ChoicePill("By hour", chartMode == "hours", { chartMode = "hours" }, Modifier.weight(1f))
                    }
                }
                val showHours = hasHourly && chartMode == "hours"
                if (showHours) {
                    Text("Hourly activity", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    UsageChart(
                        selectedHourly,
                        listOf("00", "06", "12", "18", "24"),
                        "Hourly usage for ${selectedDay}. Peak ${durationLabel(selectedHourly.maxOrNull() ?: 0)}."
                    )
                } else {
                    val topSeven = orderedApps.take(7)
                    Text("Top apps", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (topSeven.isNotEmpty()) {
                        UsageChart(
                            topSeven.map { it.durationMs },
                            topSeven.map { it.label },
                            topSeven.joinToString { "${it.label}: ${durationLabel(it.durationMs)}" },
                            selectedIndex = selectedAppIndex,
                            onSelect = { idx -> selectedAppIndex = if (selectedAppIndex == idx) null else idx },
                            iconPackages = topSeven.map { it.packageName }
                        )
                        val open = LocalAppDetails.current
                        selectedAppIndex?.let { idx ->
                            topSeven.getOrNull(idx)?.let { app ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${app.label} · ${durationLabel(app.durationMs)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { open(app.packageName) }) { Text("Details") }
                                }
                            }
                        }
                    } else {
                        Text("No app activity recorded for this day.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            ContentPanel {
                Text(selectedDay.format(DateTimeFormatter.ofPattern("EEEE, MMM d")), style = MaterialTheme.typography.titleLarge)
                when {
                    selectedSnapshot == null || !selectedSnapshot.available || !selectedSnapshot.historyAvailable ->
                        EmptyState("No app history for this day", "Android hasn’t provided these app details.")
                    orderedApps.isEmpty() ->
                        EmptyState("No app usage recorded", "No foreground app usage was recorded on this day.")
                    else -> {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(durationLabel(selectedSnapshot.totalMs), style = MaterialTheme.typography.displayMedium)
                            Text("total", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                        }
                        val remaining = goalMs - selectedSnapshot.totalMs
                        val statusText = when {
                            remaining > 60_000L -> "${durationLabel(remaining)} under goal"
                            remaining >= 0L -> "Within goal"
                            else -> "${durationLabel(-remaining)} over goal"
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = if (remaining >= 0L) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                                Text(statusText, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                            if (selectedSnapshot.unlocks > 0) Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape) {
                                Text("${selectedSnapshot.unlocks} unlocks", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                        var showAll by remember(selectedDayIso) { mutableStateOf(false) }
                        AppList(if (showAll) orderedApps else orderedApps.take(3))
                        if (orderedApps.size > 3) TextButton(onClick = { showAll = !showAll }) {
                            Text(if (showAll) "Show less" else "Show all ${orderedApps.size} apps")
                        }
                    }
                }
            }

            ContentPanel {
                Text("Daily average", style = MaterialTheme.typography.titleLarge)
                Text(durationLabel(average), style = MaterialTheme.typography.displayMedium)
                val selectedBarIndex = selectedWeek.indexOfFirst { it.first == selectedDay }.takeIf { it >= 0 }
                UsageChart(
                    selectedWeek.map { if (it.first.isAfter(today)) 0L else it.second.totalMs },
                    selectedWeek.map { it.first.format(DateTimeFormatter.ofPattern("EE")) },
                    selectedWeek.joinToString { "${it.first}: ${durationLabel(it.second.totalMs)}" },
                    selectedIndex = selectedBarIndex,
                    onSelect = { idx ->
                        val picked = selectedWeek[idx].first
                        if (!picked.isAfter(today)) selectedDayIso = picked.toString()
                    },
                    goalMs = goalMs
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${recordedDays.size} of ${elapsedDays.size} elapsed days recorded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (recordedDays.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                        Text("$daysUnderGoal/${recordedDays.size} within goal", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }

            val weekApps = selectedWeek.flatMap { it.second.apps }
            val overrides = preferences?.categoryOverrides.orEmpty()
            val categories = remember(weekApps, overrides) { categoryTotals(weekApps, overrides).take(5) }
            if (categories.isNotEmpty()) {
                val topCategory = categories.maxOf { it.second }.coerceAtLeast(1L)
                ContentPanel {
                    Text("By category", style = MaterialTheme.typography.titleLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        categories.forEach { (name, duration) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium)
                                    Text(durationLabel(duration), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                    Box(Modifier.fillMaxWidth((duration.toFloat() / topCategory).coerceIn(0.04f, 1f)).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                                }
                            }
                        }
                    }
                }
            }

            val topWeekApps = weekApps.groupBy { it.packageName }.map { (_, list) ->
                list.first().copy(durationMs = list.sumOf { it.durationMs }, openings = list.sumOf { it.openings })
            }.sortedByDescending { it.durationMs }.take(5)

            WeeklyComparison(selectedWeek, previousWeek)
            WeeklyHabitReview(selectedWeek, previousWeek, goal) { model.openPage("Focus") }
            TextButton(onClick = {
                scope.launch {
                    shareWeeklySummary(context, selectedWeek, average, daysUnderGoal, recordedDays.size, topWeekApps.firstOrNull()?.label, dark = darkCard)
                }
            }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Rounded.Share, null)
                Spacer(Modifier.width(8.dp))
                Text("Share weekly summary")
            }

            val peak = selectedWeek.flatMap { it.second.hourly.withIndex().toList() }.groupBy { it.index }.maxByOrNull { it.value.sumOf { v -> v.value } }
            if (peak != null && peak.value.sumOf { it.value } > 0) ContentPanel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text("Your busiest hour", style = MaterialTheme.typography.titleMedium)
                Text("${peak.key}:00", style = MaterialTheme.typography.headlineLarge)
                Text("A good time to plan a little breathing room.", style = MaterialTheme.typography.bodyMedium)
            }
            SectionTitle("Apps taking your time")
            if (topWeekApps.isEmpty()) EmptyState("No activity yet", "Your app breakdown will appear here when Android has usage data.")
            AppList(topWeekApps)
            InfoDisclosure("About these numbers", "Daily averages count elapsed recorded days in the selected Sunday–Saturday week. Comparisons match the same weekdays from the prior week. Hourly totals are saved locally as days are recorded.")
        }
    }
    }
}
