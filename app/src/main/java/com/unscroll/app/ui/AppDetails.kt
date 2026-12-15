package com.unscroll.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

@Composable internal fun WeeklyComparison(current: List<Pair<LocalDate,UsageSnapshot>>,previous: List<Pair<LocalDate,UsageSnapshot>>) {
    ContentPanel {
        Text("Weekly comparison",style=MaterialTheme.typography.titleLarge)
        Text(comparisonLabel(current.map { it.second },previous.map { it.second }),style=MaterialTheme.typography.titleMedium)
        if(current.size==7 && previous.size==7) {
            Text("${previous.first().first} – ${previous.last().first}",style=MaterialTheme.typography.bodySmall)
            Text("${previous.count { it.second.historyAvailable }}/7 days recorded",style=MaterialTheme.typography.bodySmall)
            Text("Today is a partial day. Comparisons use the last seven days and the seven before them.",style=MaterialTheme.typography.bodySmall)
        }
    }
}

private data class HourlyReading(val data: UsageSnapshot?=null,val failed: Boolean=false)

@Composable internal fun AppDetailsScreen(model: UnscrollViewModel,packageName: String) {
    val week by model.week.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val apps by model.installed.collectAsStateWithLifecycle()
    val previous by model.previousWeek.collectAsStateWithLifecycle()
    val label=apps.firstOrNull { it.packageName==packageName }?.label ?: week.flatMap { it.second.apps }.firstOrNull { it.packageName==packageName }?.label ?: packageName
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
        InfoDisclosure("About these readings","Opening counts and usage are estimated from Android events. Blank older days may be unavailable rather than zero; saved daily totals are used when live events are no longer retained.")
    }
}
