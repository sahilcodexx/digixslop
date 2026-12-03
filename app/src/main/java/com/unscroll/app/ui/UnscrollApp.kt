@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.unscroll.app.ui

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.unscroll.app.data.*
import com.unscroll.app.domain.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class Destination(val route: String, val icon: ImageVector)
private val destinations = listOf(Destination("Today", Icons.Rounded.WbSunny), Destination("Insights", Icons.Rounded.BarChart), Destination("Limits", Icons.Rounded.Tune), Destination("Focus", Icons.Rounded.FilterCenterFocus))

@Composable fun UnscrollApp(model: UnscrollViewModel) {
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val p = preferences
    UnscrollTheme(p ?: Preferences()) {
        if (p == null) { Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) { CircularProgressIndicator() }; return@UnscrollTheme }
        if (!p.onboarded) { Welcome { model.update(p.copy(onboarded=true)) }; return@UnscrollTheme }
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route ?: "Today"
        val today by model.today.collectAsStateWithLifecycle()
        val busy by model.busy.collectAsStateWithLifecycle()
        val error by model.error.collectAsStateWithLifecycle()
        BoxWithConstraints {
            val expanded = maxWidth >= 720.dp
            Scaffold(topBar={
                TopAppBar(title={ Text(if(route == "Today") "Unscroll" else route, fontWeight=FontWeight.SemiBold) }, navigationIcon={ if(route !in destinations.map { it.route }) IconButton(onClick={nav.popBackStack()}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Back") } }, actions={
                    if(route in destinations.map { it.route }) IconButton(onClick={nav.navigate("Settings")}) { Icon(Icons.Rounded.Settings,"Settings") }
                })
            }, bottomBar={ if(!expanded && route in destinations.map { it.route }) NavigationBar { destinations.forEach { d -> NavigationBarItem(selected=route==d.route,onClick={nav.navigate(d.route) { popUpTo("Today") { saveState=true }; launchSingleTop=true; restoreState=true }}, icon={Icon(d.icon,d.route)}, label={Text(d.route)}) } } }) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    if(expanded) NavigationRail { destinations.forEach { d -> NavigationRailItem(selected=route==d.route,onClick={nav.navigate(d.route) { launchSingleTop=true }},icon={Icon(d.icon,d.route)},label={Text(d.route)}) } }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(nav,"Today") {
                            composable("Today") { TodayScreen(today,p,busy,error,model::refresh,{nav.navigate("Focus")},{nav.navigate("All apps")}) }
                            composable("Insights") { val week by model.week.collectAsStateWithLifecycle(); InsightsScreen(week,today.available) }
                            composable("Limits") { LimitsScreen(model) }
                            composable("Focus") { FocusScreen(model) }
                            composable("All apps") { AppsScreen(today.apps) }
                            composable("Settings") { SettingsScreen(p,model::update,today.available,{nav.navigate("Permission health")},{nav.navigate("Privacy")},{nav.navigate("Data management")}) }
                            composable("Permission health") { PermissionScreen(today.available) }
                            composable("Privacy") { PrivacyScreen() }
                            composable("Data management") { DataScreen() }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Welcome(onContinue: () -> Unit) {
    Scaffold { insets -> Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(horizontal=28.dp,vertical=32.dp), verticalArrangement=Arrangement.spacedBy(24.dp)) {
        Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=CircleShape,modifier=Modifier.size(88.dp)) { Box(contentAlignment=Alignment.Center) { Icon(Icons.Rounded.Spa,null,Modifier.size(40.dp)) } }
        Text("A little less scroll.\nA little more life.",style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.SemiBold)
        Text("Make room for what matters, one intentional moment at a time.",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        FeatureRow(Icons.Rounded.Insights,"Understand your habits","Real usage, explained simply.")
        FeatureRow(Icons.Rounded.SelfImprovement,"Protect your attention","Set gentle limits and make time to focus.")
        FeatureRow(Icons.Rounded.Lock,"Your life stays yours","On-device storage. No account. No tracking.")
        Spacer(Modifier.weight(1f))
        Text("Usage access enables insights. App blocking is optional and needs a separate, voluntary permission.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick=onContinue,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) { Text("Find your balance"); Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Rounded.ArrowForward,null) }
    } }
}
@Composable private fun FeatureRow(icon: ImageVector,title: String,subtitle: String) { Row(horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically) { Icon(icon,null,tint=MaterialTheme.colorScheme.primary); Column { Text(title,style=MaterialTheme.typography.titleMedium); Text(subtitle,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant) } } }
@Composable internal fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(bottom=28.dp),verticalArrangement=Arrangement.spacedBy(20.dp),content=content) }
@Composable private fun SectionTitle(title: String, action: String? = null,onClick: () -> Unit = {}) { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) { Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f)); if(action!=null) TextButton(onClick=onClick) { Text(action) } } }
@Composable private fun AccessCard() {
    val context = LocalContext.current
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer),shape=RoundedCornerShape(28.dp)) { Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.QueryStats,null)
        Text("Your habits, in perspective",style=MaterialTheme.typography.headlineSmall)
        Text("Connect Android usage access to see your actual app activity. Your data stays on this phone.")
        Button(onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,Uri.parse("package:${context.packageName}")))}) { Text("Connect usage access") }
        Text("You can still use the focus timer without this access.",style=MaterialTheme.typography.bodySmall)
    } }
}
@Composable private fun TodayScreen(data: UsageSnapshot,p: Preferences,busy: Boolean,error: String?,refresh: () -> Unit,focus: () -> Unit,allApps: () -> Unit) {
    ScreenColumn {
        Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale.getDefault())),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error!=null) { Text(error,color=MaterialTheme.colorScheme.error); TextButton(onClick=refresh){Text("Try again")} }
        if(!data.available) AccessCard() else {
            Card(shape=RoundedCornerShape(32.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("TODAY’S APP TIME",style=MaterialTheme.typography.labelLarge)
                    Text(durationLabel(data.totalMs),style=MaterialTheme.typography.displayLarge,fontWeight=FontWeight.Medium)
                    LinearProgressIndicator(progress={(data.totalMs/(p.goalMinutes*60_000f)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(8.dp).clip(CircleShape))
                    Text("${durationLabel((p.goalMinutes*60_000L-data.totalMs).coerceAtLeast(0))} left of your ${durationLabel(p.goalMinutes*60_000L)} daily goal",style=MaterialTheme.typography.bodyMedium)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Metric("Unlock events",data.unlocks.toString(),Modifier.weight(1f))
                Metric("Est. openings",data.apps.sumOf { it.openings }.toString(),Modifier.weight(1f))
            }
            SectionTitle("Your daily rhythm")
            UsageBars(data.hourly,listOf("00","06","12","18"),"Estimated hourly foreground app usage. Peak ${durationLabel(data.hourly.maxOrNull() ?: 0)}.")
            Text("Foreground time and openings are estimates. Multi-window use and missing system events can affect totals.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            SectionTitle("Most used apps","See all",allApps)
            if(data.apps.isEmpty()) EmptyState("A fresh start","No app activity is available yet. Use your phone, then refresh.")
            data.apps.take(4).forEach { AppRow(it) }
            TextButton(onClick=refresh,modifier=Modifier.align(Alignment.End)) { Icon(Icons.Rounded.Refresh,null); Text("Refresh usage") }
        }
        FilledTonalButton(onClick=focus,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) { Icon(Icons.Rounded.SelfImprovement,null); Spacer(Modifier.width(8.dp)); Text("Make space to focus") }
    }
}
@Composable private fun Metric(label: String,value: String,modifier: Modifier=Modifier) { Surface(modifier=modifier,shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surfaceContainer) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(value,style=MaterialTheme.typography.headlineMedium); Text(label,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant) } } }
@Composable private fun AppRow(app: AppUsage) { ListItem(headlineContent={Text(app.label)},supportingContent={Text("${app.openings} estimated openings")},leadingContent={ AppIcon(app.packageName,app.label) },trailingContent={Text(durationLabel(app.durationMs),style=MaterialTheme.typography.titleMedium)},colors=ListItemDefaults.colors(containerColor=MaterialTheme.colorScheme.surface)) }
@Composable private fun EmptyState(title: String,body: String) { Column(Modifier.fillMaxWidth().padding(vertical=24.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(title,style=MaterialTheme.typography.titleLarge); Text(body,color=MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun UsageBars(values: List<Long>,labels: List<String>,summary: String) {
    val color=MaterialTheme.colorScheme.primary
    val track=MaterialTheme.colorScheme.surfaceContainerHigh
    Column(Modifier.semantics { contentDescription=summary }) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val max=(values.maxOrNull() ?: 1).coerceAtLeast(1)
            val slot=size.width/values.size.coerceAtLeast(1)
            values.forEachIndexed { index, value ->
                val width=slot*0.58f
                drawRoundRect(track,Offset(index*slot+(slot-width)/2,0f),Size(width,size.height),CornerRadius(8f))
                val height=(value.toFloat()/max*size.height).coerceAtLeast(3f)
                drawRoundRect(color,Offset(index*slot+(slot-width)/2,size.height-height),Size(width,height),CornerRadius(8f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top=10.dp),horizontalArrangement=Arrangement.SpaceBetween) { labels.forEach { Text(it,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}
@Composable private fun InsightsScreen(week: List<Pair<LocalDate,UsageSnapshot>>,available: Boolean) {
    ScreenColumn {
        Text("A wider perspective",style=MaterialTheme.typography.headlineMedium)
        Text("Notice your patterns. Choose what to change.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(!available) AccessCard() else {
            val days=week.filter { it.second.available }
            val average=if(days.isEmpty()) 0 else days.sumOf { it.second.totalMs }/days.size
            Surface(shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surfaceContainer) { Column(Modifier.fillMaxWidth().padding(24.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("LAST 7 CALENDAR DAYS",style=MaterialTheme.typography.labelLarge)
                Text(durationLabel(average),style=MaterialTheme.typography.displayMedium)
                Text("Daily average · includes today’s partial day",style=MaterialTheme.typography.bodyMedium)
            } }
            SectionTitle("App time through the week")
            UsageBars(week.map { it.second.totalMs },week.map { it.first.format(DateTimeFormatter.ofPattern("EEEEE")) },week.joinToString { "${it.first}: ${durationLabel(it.second.totalMs)}" })
            val peak=week.flatMap { it.second.hourly.withIndex().toList() }.groupBy { it.index }.maxByOrNull { it.value.sumOf { v -> v.value } }
            if(peak!=null && peak.value.sumOf { it.value }>0) {
                FeatureRow(Icons.Rounded.Lightbulb,"Your busiest hour is ${peak.key}:00","Try protecting a little space around this time.")
            }
            SectionTitle("Apps taking your attention")
            week.flatMap { it.second.apps }.groupBy { it.packageName }.map { (_,apps) -> apps.first().copy(durationMs=apps.sumOf { it.durationMs },openings=apps.sumOf { it.openings }) }.sortedByDescending { it.durationMs }.take(5).forEach { AppRow(it) }
            Text("Android retains a limited event history. An empty day can mean no retained data rather than zero usage.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable private fun AppsScreen(apps: List<AppUsage>) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal=24.dp)) {
        OutlinedTextField(value=query,onValueChange={query=it},label={Text("Search your usage")},leadingIcon={Icon(Icons.Rounded.Search,null)},modifier=Modifier.fillMaxWidth(),singleLine=true)
        LazyColumn { items(apps.filter { it.label.contains(query,true) },key={it.packageName}) { AppRow(it) } }
    }
}

@Composable private fun LimitsScreen(model: UnscrollViewModel) {
    val limits by model.limits.collectAsStateWithLifecycle()
    val apps by model.installed.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<AppUsage?>(null) }
    var editing by remember { mutableStateOf<LimitEntity?>(null) }
    val context=LocalContext.current
    var disclosure by rememberSaveable { mutableStateOf(false) }
    ScreenColumn {
        Text("Boundaries, with intention.",style=MaterialTheme.typography.headlineMedium)
        Text("Choose how much room an app gets in your day.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(!blockingEnabled()) Card(shape=RoundedCornerShape(24.dp)) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Turn intentions into boundaries",style=MaterialTheme.typography.titleLarge)
            Text("Daily limits need usage access and the optional blocking service. Android always lets you turn this off.")
            FilledTonalButton(onClick={disclosure=true}) { Text("Set up app blocking") }
        } }
        Button(onClick={choosing=true},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) { Icon(Icons.Rounded.Add,null); Text("Create a daily limit") }
        if(limits.isEmpty()) EmptyState("Start with one app","A small, realistic boundary is a good place to begin.")
        limits.forEach { rule ->
            Card(shape=RoundedCornerShape(24.dp)) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(rule.label,style=MaterialTheme.typography.titleLarge); Text("${rule.minutes} minutes each day",color=MaterialTheme.colorScheme.onSurfaceVariant) }; Switch(checked=rule.enabled,onCheckedChange={model.saveLimit(rule.copy(enabled=it))}) }
                Row { TextButton(onClick={editing=rule; selected=AppUsage(rule.packageName,rule.label,0,0)}) { Text("Edit") }; TextButton(onClick={model.deleteLimit(rule.id)}) { Text("Remove") } }
            } }
        }
        Text("Daily app-time limits are available in this build. Schedules, shared budgets and intentional pauses are planned next.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if(disclosure) AlertDialog(onDismissRequest={disclosure=false},icon={Icon(Icons.Rounded.Shield,null)},title={Text("Optional app-blocking access")},text={Text("Unscroll uses Android Accessibility to detect which app opens and display your daily-limit screen. It receives app package changes only. It does not read screen content, messages, passwords or screenshots. All data stays on this device. You may disable the service at any time in Android Settings. Usage access is also needed to check your daily budgets.")},confirmButton={TextButton(onClick={disclosure=false; context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}) {Text("I agree · open settings")}},dismissButton={TextButton(onClick={disclosure=false}) {Text("Not now")}})
    if(choosing) AppPicker(apps,onDismiss={choosing=false},onSelect={selected=it; editing=null; choosing=false})
    selected?.let { app ->
        var minutes by remember(app.packageName) { mutableStateOf((editing?.minutes ?: 30).toString()) }
        val number=minutes.toIntOrNull()
        AlertDialog(onDismissRequest={selected=null},title={Text("Make space around ${app.label}")},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)) { Text("Choose a daily allowance that feels realistic."); OutlinedTextField(value=minutes,onValueChange={minutes=it.filter(Char::isDigit).take(4)},label={Text("Minutes per day")},singleLine=true); Text("Resets at local midnight. Essential system apps remain accessible.",style=MaterialTheme.typography.bodySmall) }},confirmButton={TextButton(enabled=number!=null && number in 1..1440,onClick={model.saveLimit(LimitEntity(editing?.id ?: 0,app.packageName,app.label,number!!)); selected=null}) {Text("Save limit")}},dismissButton={TextButton(onClick={selected=null}){Text("Cancel")}})
    }
}
@Composable private fun AppPicker(apps: List<AppUsage>,onDismiss: () -> Unit,onSelect: (AppUsage) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest=onDismiss) { Column(Modifier.fillMaxWidth().padding(horizontal=24.dp)) {
        Text("Choose an app",style=MaterialTheme.typography.headlineSmall)
        OutlinedTextField(query,{query=it},label={Text("Search installed apps")},modifier=Modifier.fillMaxWidth().padding(vertical=16.dp),singleLine=true)
        LazyColumn(Modifier.fillMaxWidth().heightIn(max=480.dp)) { items(apps.filter { it.label.contains(query,true) },key={it.packageName}) { app -> TextButton(onClick={onSelect(app)},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) { Text(app.label,Modifier.weight(1f),textAlign=TextAlign.Start); Icon(Icons.Rounded.Add,"Select ${app.label}") } } }
        Spacer(Modifier.height(24.dp))
    } }
}
@Composable private fun FocusScreen(model: UnscrollViewModel) {
    val clock by model.clock.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(clock) { while(true) { now=SystemClock.elapsedRealtime(); delay(250) } }
    val remaining=clock.remaining(now,model.boot)
    LaunchedEffect(remaining,clock.running) { if(clock.running && remaining==0L) model.finishFocus(true) }
    var minutes by rememberSaveable { mutableFloatStateOf(25f) }
    val active=clock.remainingMs>0
    ScreenColumn {
        Text(if(active) "One thing at a time." else "Time for what matters.",style=MaterialTheme.typography.headlineMedium)
        Text(if(active) "You’ve made a little space. Settle into it." else "A quiet moment to give your attention a direction.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth().heightIn(min=280.dp).padding(24.dp),contentAlignment=Alignment.Center) {
            CircularProgressIndicator(progress={if(active) (remaining.toFloat()/clock.totalMs.coerceAtLeast(1)).coerceIn(0f,1f) else 1f},modifier=Modifier.size(240.dp),strokeWidth=10.dp,strokeCap=StrokeCap.Round)
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(if(active) "%02d:%02d".format(remaining/60_000,(remaining/1000)%60) else "${minutes.toInt()}:00",style=MaterialTheme.typography.displayLarge,fontWeight=FontWeight.Medium)
                Text(if(active) if(clock.running) "FOCUSING" else "PAUSED" else "YOUR NEXT SESSION",style=MaterialTheme.typography.labelLarge)
            }
        }
        if(active) {
            Button(onClick=model::toggleFocus,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) { Icon(if(clock.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,null); Text(if(clock.running) "Pause session" else "Resume session") }
            TextButton(onClick={model.finishFocus(false)},modifier=Modifier.align(Alignment.CenterHorizontally)) {Text("End session")}
        } else {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterHorizontally)) { listOf(25,50,90).forEach { m -> FilterChip(selected=minutes.toInt()==m,onClick={minutes=m.toFloat()},label={Text("$m min")}) } }
            Slider(value=minutes,onValueChange={minutes=it},valueRange=5f..120f,steps=22,modifier=Modifier.semantics { contentDescription="Focus duration in minutes" })
            Button(onClick={model.startFocus(minutes.toInt())},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) {Icon(Icons.Rounded.PlayArrow,null); Text("Begin focus")}
        }
        Text("The timer continues when you leave the app. Focus-specific blocking, breaks and completion notifications are not available yet.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        SectionTitle("Moments you made")
        if(history.isEmpty()) EmptyState("Your first moment starts here","Completed sessions will appear here, saved only on your phone.")
        history.take(10).forEach { session -> ListItem(headlineContent={Text(session.label)},supportingContent={Text(java.time.Instant.ofEpochMilli(session.endedAt).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM · HH:mm")))},trailingContent={Text(durationLabel(session.durationMs))},leadingContent={Icon(Icons.Rounded.CheckCircle,null)}) }
    }
}
@Composable private fun SettingsScreen(p: Preferences,update: (Preferences)->Unit,usage: Boolean,health: () -> Unit,privacy: () -> Unit,data: () -> Unit) {
    ScreenColumn {
        SectionTitle("Make it yours")
        Text("Appearance",style=MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("system","light","dark").forEach { mode -> FilterChip(selected=p.theme==mode,onClick={update(p.copy(theme=mode))},label={Text(mode.replaceFirstChar(Char::uppercase))}) } }
        PreferenceSwitch("Wallpaper colors","Use Android dynamic colors",p.dynamic){update(p.copy(dynamic=it))}
        PreferenceSwitch("True black","A darker canvas in dark mode",p.trueBlack){update(p.copy(trueBlack=it))}
        HorizontalDivider()
        Text("Daily app-time goal · ${durationLabel(p.goalMinutes*60_000L)}",style=MaterialTheme.typography.titleMedium)
        Slider(value=p.goalMinutes.toFloat(),onValueChange={update(p.copy(goalMinutes=it.toInt()))},valueRange=30f..480f,steps=14,modifier=Modifier.semantics { contentDescription="Daily usage goal in minutes" })
        OutlinedButton(onClick=health,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Rounded.VerifiedUser,null); Text("Permission health") }
        OutlinedButton(onClick=privacy,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Lock,null); Text("Privacy & data") }
        OutlinedButton(onClick=data,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Storage,null); Text("Data management") }
        Text("Unscroll · 0.1.0 preview",style=MaterialTheme.typography.labelLarge)
        Text("Built for a more intentional day. No account, ads or subscriptions.",color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun PreferenceSwitch(title: String,subtitle: String,value: Boolean,change: (Boolean)->Unit) { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { Column(Modifier.weight(1f)) {Text(title,style=MaterialTheme.typography.titleMedium); Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}; Switch(value,change) } }
@Composable private fun blockingEnabled(): Boolean {
    val context=LocalContext.current
    val enabled=Settings.Secure.getString(context.contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    return enabled.split(':').any { it.contains("${context.packageName}/") && it.contains("BlockingService") }
}
@Composable private fun PermissionScreen(usage: Boolean) {
    val context=LocalContext.current
    val blocking=blockingEnabled()
    ScreenColumn {
        Text("You’re in control.",style=MaterialTheme.typography.headlineMedium)
        FeatureRow(Icons.Rounded.QueryStats,"Usage access · ${if(usage) "connected" else "not connected"}","Required for real usage insights and daily budgets.")
        Button(onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}) {Text("Manage usage access")}
        FeatureRow(Icons.Rounded.Shield,"App blocking · ${if(blocking) "enabled" else "off"}","Optional. Configure it from Limits after reviewing the disclosure.")
        Text("To revoke blocking, open Android Settings → Accessibility → Unscroll app blocking. Revoking access never locks you out of this app or system settings.")
    }
}
@Composable private fun PrivacyScreen() { ScreenColumn {
    Icon(Icons.Rounded.Lock,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(40.dp))
    Text("Private by design.",style=MaterialTheme.typography.headlineLarge)
    Text("Your app usage, limits, preferences and focus history are stored in this phone’s private app storage. There is no server, login, analytics SDK or Internet permission.")
    Text("Android usage access supplies app activity events. Optional Accessibility access receives package/window changes only. Unscroll never requests screen content, passwords, messages or screenshots.")
    Text("Android cloud backup is disabled. Use Data management to save a versioned JSON backup, restore, export CSV or delete local data. Backups are unencrypted; store them privately. Android retains separate usage events and can provide them again after local history deletion.")
    Text("Usage totals and opening counts are estimates. App blocking relies on Android permissions and can always be disabled. This preview has not been certified for Google Play distribution.",color=MaterialTheme.colorScheme.onSurfaceVariant)
} }

// Fixtures are confined to previews; production dashboards always use Android usage data.
@androidx.compose.ui.tooling.preview.Preview(name="Today · sage",showBackground=true,widthDp=412,heightDp=915)
@Composable private fun TodayPreview() {
    UnscrollTheme(Preferences(dynamic=false)) {
        Surface { TodayScreen(UsageSnapshot(listOf(AppUsage("preview.social","Social",72*60_000L,18),AppUsage("preview.video","Video",54*60_000L,7)),List(24) { hour -> if(hour in 8..18) (hour%4)*15*60_000L else 0L },48,true),Preferences(),false,null,{},{},{}) }
    }
}
@androidx.compose.ui.tooling.preview.Preview(name="Today · true black",showBackground=true,widthDp=412,heightDp=915)
@Composable private fun DarkTodayPreview() {
    UnscrollTheme(Preferences(dynamic=false,theme="dark",trueBlack=true)) {
        Surface { TodayScreen(UsageSnapshot(available=true),Preferences(),false,null,{},{},{}) }
    }
}
