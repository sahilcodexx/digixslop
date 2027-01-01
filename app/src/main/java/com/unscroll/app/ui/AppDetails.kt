@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.data.summary
import com.unscroll.app.domain.UsageSnapshot
import com.unscroll.app.domain.durationLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal fun comparisonLabel(current: List<UsageSnapshot>,previous: List<UsageSnapshot>): String {
    if(current.size!=7 || previous.size!=7 || (current+previous).any { !it.historyAvailable }) return "More recorded history needed"
    val before=previous.sumOf { it.totalMs }
    val after=current.sumOf { it.totalMs }
    return when {
        before==0L -> if(after==0L) "No usage in either week" else "No usage recorded in the previous week"
        after==before -> "Same as the previous week"
        else -> "${(kotlin.math.abs(after-before)*100.0/before).roundToInt()}% ${if(after>before) "more" else "less"} than the previous week"
    }
}

internal data class MatchedComparison(val currentMs: Long, val previousMs: Long, val days: Int)

internal fun matchedComparison(
    current: List<Pair<LocalDate, UsageSnapshot>>,
    previous: List<Pair<LocalDate, UsageSnapshot>>,
    today: LocalDate = LocalDate.now()
): MatchedComparison? {
    val beforeByDate = previous.filter { it.second.historyAvailable }.associateBy { it.first }
    val pairs = current.filter { it.first < today && it.second.historyAvailable }
        .mapNotNull { (date, snap) -> beforeByDate[date.minusDays(7)]?.let { snap.totalMs to it.second.totalMs } }
    if (pairs.isEmpty()) return null
    return MatchedComparison(pairs.sumOf { it.first }, pairs.sumOf { it.second }, pairs.size)
}

@Composable private fun ComparisonBarRow(label: String, valueMs: Long, peakMs: Long, fill: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(36.dp))
        Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            if (valueMs > 0L && peakMs > 0L) {
                Box(Modifier.fillMaxWidth((valueMs.toFloat() / peakMs).coerceIn(0.05f, 1f)).fillMaxHeight().clip(CircleShape).background(fill))
            }
        }
        Text(durationLabel(valueMs), style = MaterialTheme.typography.labelLarge, modifier = Modifier.widthIn(min = 58.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable internal fun WeeklyComparison(current: List<Pair<LocalDate,UsageSnapshot>>,previous: List<Pair<LocalDate,UsageSnapshot>>) {
    val dateFmt = DateTimeFormatter.ofPattern("d MMM")
    val matched = matchedComparison(current, previous)
    ContentPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("vs last week", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (previous.size == 7) {
                Text("${previous.first().first.format(dateFmt)} – ${previous.last().first.format(dateFmt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (matched == null) {
            Text("Need more days", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val delta = matched.currentMs - matched.previousMs
            val increased = delta > 0L
            val pillColor = if (delta == 0L) MaterialTheme.colorScheme.surfaceContainerHighest
                else if (increased) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer
            Surface(color = pillColor, shape = CircleShape) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (delta != 0L) Icon(if (increased) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, null, Modifier.size(16.dp))
                    Text(if (delta == 0L) "Same" else durationLabel(kotlin.math.abs(delta)), style = MaterialTheme.typography.titleMedium)
                    Text("${matched.days}d matched", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val peak = maxOf(matched.currentMs, matched.previousMs).coerceAtLeast(1L)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ComparisonBarRow("Last", matched.previousMs, peak, MaterialTheme.colorScheme.outlineVariant)
                ComparisonBarRow("This", matched.currentMs, peak, if (increased) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

private data class HourlyReading(val data: UsageSnapshot?=null,val failed: Boolean=false)

@Composable internal fun AppDetailsScreen(model: UnscrollViewModel,packageName: String) {
    val week by model.week.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val apps by model.installed.collectAsStateWithLifecycle()
    val rules by model.limits.collectAsStateWithLifecycle()
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val previous by model.previousWeek.collectAsStateWithLifecycle()
    val label=apps.firstOrNull { it.packageName==packageName }?.label ?: week.flatMap { it.second.apps }.firstOrNull { it.packageName==packageName }?.label ?: packageName
    val detectedCategory=today.apps.firstOrNull { it.packageName==packageName }?.category ?: week.flatMap { it.second.apps }.firstOrNull { it.packageName==packageName }?.category ?: "Other"
    val activeCategory=preferences?.categoryOverrides?.get(packageName) ?: detectedCategory
    val existingLimit=individualAppLimit(rules,packageName)
    var editingLimit by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val hourly by produceState(HourlyReading(),packageName,today,revision) {
        value=try { HourlyReading(model.appHours(packageName)) } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel } catch(_: Exception) { HourlyReading(failed=true) }
    }
    var pending by remember { mutableStateOf(false) }
    LaunchedEffect(hourly) {
        pending=false
        if(hourly.data==null && !hourly.failed) { kotlinx.coroutines.delay(1000); pending=true }
    }
    fun perApp(days: List<Pair<LocalDate,UsageSnapshot>>)=days.map { (date,data) -> date to data.copy(apps=data.apps.filter { it.packageName==packageName }) }
    val selectedWeek=perApp(week)
    ScreenColumn {
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            AppIcon(packageName,label)
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.headlineMedium)
        }
        val current=today.apps.firstOrNull { it.packageName==packageName }
        ContentPanel(color=MaterialTheme.colorScheme.tertiaryContainer) {
            Text("Today",style=MaterialTheme.typography.titleMedium)
            Text(if(today.available) durationLabel(current?.durationMs ?: 0) else "Usage access off",style=MaterialTheme.typography.headlineLarge)
            if(today.available) Text("${current?.openings ?: 0} estimated openings")
            Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Text(existingLimit?.let { if(it.enabled) it.summary() else "Limit paused" } ?: "No daily limit set",style=MaterialTheme.typography.bodySmall)
                Button(colors=cardButtonColors(),elevation=null,shapes=ButtonDefaults.shapes(),onClick={editingLimit=true}) {
                    Text(if(existingLimit==null) "Set daily limit" else "Edit limit")
                }
            }
        }
        if(today.available) ContentPanel {
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                Text("Today by hour",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                TextButton(onClick={revision++; model.refresh()}) { Text("Refresh") }
            }
            val data=hourly.data
            when {
                hourly.failed -> Text("Couldn’t read hourly usage. Refresh to try again.")
                data!=null && !data.available -> Text("Connect usage access to see hourly readings.")
                data!=null -> UsageChart(data.hourly,listOf("00","06","12","18","24"),data.hourly.mapIndexed { hour,time -> "$hour:00 ${durationLabel(time)}" }.joinToString())
                else -> Box(Modifier.fillMaxWidth().height(112.dp)) { if(pending) Text("Reading hours…") }
            }
        }
        ContentPanel {
            Text("Last seven days",style=MaterialTheme.typography.titleLarge)
            UsageChart(selectedWeek.map { it.second.totalMs },selectedWeek.map { it.first.format(DateTimeFormatter.ofPattern("EE")) },selectedWeek.joinToString { "${it.first}: ${if(it.second.historyAvailable) durationLabel(it.second.totalMs) else "unavailable"}" })
            Text("${selectedWeek.count { it.second.historyAvailable }}/7 days recorded",style=MaterialTheme.typography.bodySmall)
        }
        WeeklyComparison(selectedWeek,perApp(previous))
        ContentPanel {
            Text("Category",style=MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                com.unscroll.app.domain.appCategories.forEach { category ->
                    FilterChip(selected=activeCategory==category,onClick={model.setCategoryOverride(packageName,category)},label={Text(category)})
                }
            }
        }
        InfoDisclosure("About these readings","Opening counts and usage are estimated from Android events. Blank older days may be unavailable rather than zero; saved daily totals are used when live events are no longer retained.")
    }
    if(editingLimit) {
        LimitEditor(existingLimit,apps,model,{editingLimit=false},setOf(packageName),"DAILY",simple=true,saved={editingLimit=false})
    }
}
