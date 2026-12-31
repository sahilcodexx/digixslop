@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import android.content.ComponentName
import android.os.Build
import android.app.StatusBarManager
import android.graphics.drawable.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.data.*
import com.unscroll.app.domain.*
import com.unscroll.app.service.FocusTileService
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Content priority: habits and chosen apps, breaks, bedtime, then essential-app exclusions. */
@Composable internal fun HabitScreen(model: UnscrollViewModel) {
    val context=LocalContext.current
    val app=context.applicationContext as UnscrollApplication
    val p by app.habits.settings.collectAsStateWithLifecycle()
    val installed by model.installed.collectAsStateWithLifecycle()
    val loading by model.installedLoading.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var paymentConfirm by remember { mutableStateOf(false) }
    fun save(value: HabitSettings) { runCatching { app.habits.update(value) }.onFailure { error="Couldn’t save. Try again." } }
    var editingTime by remember { mutableStateOf<Boolean?>(null) }
    fun time(start: Boolean) { editingTime=start }
    ScreenColumn {
        if(error!=null) Text(error!!,color=MaterialTheme.colorScheme.error)
        ContentPanel {
            Text("Use apps with purpose",style=MaterialTheme.typography.headlineSmall)
            OutlinedButton(enabled=!loading,onClick={picker="apps"}) { Text(if(p.apps.isEmpty()) "Choose apps" else "${p.apps.size} apps selected") }
            PreferenceSwitch("Opening pause","Choose a reason before opening a selected app",p.pause) { save(p.copy(pause=it)) }
            PreferenceSwitch("Frequent-open reminders","A nudge after 8 openings in an hour",p.reminders) { save(p.copy(reminders=it)) }
            if(!blockingEnabled()) TextButton(onClick={model.openPage("Permission health")}) { Text("Connect app blocking") }
            if(p.reminders && !com.unscroll.app.service.Reminders.allowed(context)) Text("Allow notifications in Settings → Reminders.",style=MaterialTheme.typography.bodySmall)
        }
        ContentPanel {
            Text("Short breaks",style=MaterialTheme.typography.titleLarge)
            PreferenceSwitch("Allow short breaks","2 or 5 minutes, then restrictions return",p.breaks) { save(p.copy(breaks=it)) }
            if(p.breaks) {
                Text("Cooldown after each break",style=MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(15,30,60).forEach { n -> ChoicePill("${n}m",p.cooldownMinutes==n,{save(p.copy(cooldownMinutes=n))},Modifier.weight(1f)) }
                }
                BreakChoices(model,app)
            }
        }
        ContentPanel {
            Text("Bedtime routine",style=MaterialTheme.typography.titleLarge)
            PreferenceSwitch("Quiet evenings","Restrict selected apps nightly",p.bedtime) { save(p.copy(bedtime=it)) }
            if(p.bedtime) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick={time(true)},modifier=Modifier.weight(1f)) { Text("Start  ${"%02d:%02d".format(p.start/60,p.start%60)}") }
                    OutlinedButton(onClick={time(false)},modifier=Modifier.weight(1f)) { Text("End  ${"%02d:%02d".format(p.end/60,p.end%60)}") }
                }
            }
        }
        ContentPanel {
            Text("Essential apps",style=MaterialTheme.typography.titleLarge)
            PreferenceSwitch("Protect payment apps","Keep GPay, PhonePe, Wallet & UPI safe",p.safePayments) { if(it) save(p.copy(safePayments=true)) else paymentConfirm=true }
            OutlinedButton(enabled=!loading,onClick={picker="excluded"}) { Text("Always allowed (${p.excluded.size})") }
            Text("Calls, Settings, launcher & keyboard stay open.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ContentPanel {
            Text("Quick Settings tile",style=MaterialTheme.typography.titleLarge)
            if(Build.VERSION.SDK_INT>=33) {
                Button(onClick={ context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                    ComponentName(context,FocusTileService::class.java),"digixslop Focus",
                    Icon.createWithResource(context,com.unscroll.app.R.drawable.ic_focus_tile),context.mainExecutor) {} }) { Text("Add Focus tile") }
            } else Text("Edit Quick Settings → add digixslop Focus.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        InfoDisclosure("About habits","Bedtime reminds ~5m early (Android may delay). Payment protection includes GPay, Google Wallet, PhonePe, Paytm, PayPal and BHIM. The Focus tile toggles a 25m session.")
    }
    if(picker!=null) {
        val exclusion=picker=="excluded"
        AppSelectionSheet(apps=if(exclusion) installed else installed.filter { it.packageName !in com.unscroll.app.service.protectedPackages(app) },selected=if(exclusion) p.excluded else p.apps,dismiss={picker=null}) { selected ->
            save(if(exclusion) p.copy(excluded=selected) else p.copy(apps=selected));picker=null
        }
    }
    editingTime?.let { start ->
        val current=if(start) p.start else p.end
        var timeError by remember { mutableStateOf<String?>(null) }
        val clock=rememberTimePickerState(initialHour=current/60,initialMinute=current%60,is24Hour=android.text.format.DateFormat.is24HourFormat(context))
        AlertDialog(onDismissRequest={editingTime=null},title={Text(if(start) "Bedtime" else "Wake-up time")},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)) { TimeInput(clock);timeError?.let { Text(it,color=MaterialTheme.colorScheme.error) } }},
            confirmButton={TextButton(onClick={
                val value=clock.hour*60+clock.minute
                if(value==(if(start) p.end else p.start)) timeError="Choose different bedtime and wake-up times."
                else {save(if(start) p.copy(start=value) else p.copy(end=value));editingTime=null}
            }) {Text("Save time")}},dismissButton={TextButton(onClick={editingTime=null}) {Text("Cancel")}})
    }
    if(paymentConfirm) AlertDialog(onDismissRequest={paymentConfirm=false},title={Text("Allow payment restrictions?")},text={Text("Existing limits and focus selections may prevent payments. Your always-allowed apps remain protected.")},confirmButton={TextButton(onClick={save(p.copy(safePayments=false));paymentConfirm=false}) {Text("Allow restrictions")}},dismissButton={TextButton(onClick={paymentConfirm=false}) {Text("Keep protected")}})
}

@Composable private fun BreakChoices(model: UnscrollViewModel,app: UnscrollApplication) {
    val rules by model.limits.collectAsStateWithLifecycle()
    val usage by model.today.collectAsStateWithLifecycle()
    val prefs by model.preferences.collectAsStateWithLifecycle()
    val clock by model.clock.collectAsStateWithLifecycle()
    val installed by model.installed.collectAsStateWithLifecycle()
    val settings by app.habits.settings.collectAsStateWithLifecycle()
    val revision by app.habits.events.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    val focusActive=clock.running && clock.remaining(now,app.boot)>0
    val safe=com.unscroll.app.service.protectedPackages(app)
    val candidates=(rules.flatMap { it.packages() } + if(focusActive) prefs?.focusApps.orEmpty() else emptySet()) + if(settings.asleep(java.time.ZonedDateTime.now())) settings.apps else emptySet()
    val hasActiveBreak=candidates.any { app.habits.breakUntil(it)!=null }
    LaunchedEffect(revision,hasActiveBreak) {
        now=android.os.SystemClock.elapsedRealtime()
        while(hasActiveBreak) { kotlinx.coroutines.delay(1000); now=android.os.SystemClock.elapsedRealtime() }
    }
    installed.filter { it.packageName in candidates && it.packageName !in safe && (restrictedApp(it.packageName,rules,usage) || focusActive && it.packageName in prefs?.focusApps.orEmpty() || it.packageName in settings.apps && settings.asleep(java.time.ZonedDateTime.now())) }.forEach { row ->
        Text(row.label,style=MaterialTheme.typography.titleSmall)
        val granted=app.habits.breakUntil(row.packageName)
        if(granted!=null) Text("Break: ${durationLabel(granted-now)} remaining",style=MaterialTheme.typography.bodySmall)
        else Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(2,5).forEach { minutes -> OutlinedButton(enabled=app.habits.canBreak(row.packageName),onClick={app.habits.takeBreak(row.packageName,minutes)},modifier=Modifier.weight(1f)) {Text("${minutes}m break")} }
        }
        if(granted==null && !app.habits.canBreak(row.packageName)) Text("Cooldown active",style=MaterialTheme.typography.bodySmall)
    }
}

@Composable internal fun WeeklyHabitReview(
    week: List<Pair<LocalDate,UsageSnapshot>>,
    previous: List<Pair<LocalDate,UsageSnapshot>>,
    goal: Int,
    onTryFocus: () -> Unit = {}
) {
    val today=LocalDate.now()
    val review=weeklyReview(week,previous,goal,today)
    val ink=LocalContentColor.current
    val goalMs=goal*60_000L
    ContentPanel(color=MaterialTheme.colorScheme.secondaryContainer) {
        Text("Weekly review",style=MaterialTheme.typography.titleLarge)
        if(review.recordedDays==0) {
            Text("Unlocks after 1 full day",style=MaterialTheme.typography.bodyMedium,color=ink.copy(alpha=.75f))
        } else {
            Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("${review.goalDays} / ${review.recordedDays}",style=MaterialTheme.typography.displayMedium)
                Text("days in goal",style=MaterialTheme.typography.bodyMedium,color=ink.copy(alpha=.75f),modifier=Modifier.padding(bottom=8.dp))
            }
            if(week.size==7) {
                val dayFmt=DateTimeFormatter.ofPattern("EEEEE")
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    week.forEach { (date,snap) ->
                        val complete=date.isBefore(today) && snap.available && snap.historyAvailable
                        val met=complete && snap.totalMs<=goalMs
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                                    .background(when {
                                        met -> ink
                                        complete -> ink.copy(alpha=.28f)
                                        else -> ink.copy(alpha=.10f)
                                    })
                            )
                            Text(date.format(dayFmt),style=MaterialTheme.typography.labelSmall,color=ink.copy(alpha=.72f))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                review.savedMs?.let { saved ->
                    val less=saved>0L
                    Surface(color=ink.copy(alpha=.10f),shape=CircleShape) {
                        Row(Modifier.padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            if(saved!=0L) Icon(if(less) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,null,Modifier.size(16.dp))
                            Text(if(saved==0L) "Same" else durationLabel(kotlin.math.abs(saved)),style=MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                review.topApp?.let { name ->
                    Surface(color=ink.copy(alpha=.10f),shape=CircleShape,modifier=Modifier.weight(1f,fill=false)) {
                        Row(Modifier.padding(start=6.dp,end=12.dp,top=4.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            review.topAppPackage?.let { AppIcon(it,name,size=24.dp) }
                            Text(name,style=MaterialTheme.typography.labelLarge,maxLines=1)
                        }
                    }
                }
            }
            Button(colors=cardButtonColors(),elevation=null,shapes=ButtonDefaults.shapes(),onClick=onTryFocus,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                Text("Try 25m focus")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward,null,Modifier.size(18.dp))
            }
        }
    }
}
