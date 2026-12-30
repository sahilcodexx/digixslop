@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.unscroll.app.data.*
import com.unscroll.app.domain.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal val LocalAppDetails=staticCompositionLocalOf<(String)->Unit> { {} }

private data class Destination(val route: String, val icon: ImageVector, val selectedIcon: ImageVector)
private val destinations = listOf(Destination("Today", Icons.Outlined.Home, Icons.Rounded.Home), Destination("Insights", Icons.Outlined.Leaderboard, Icons.Rounded.Leaderboard), Destination("Limits", Icons.Outlined.Lock, Icons.Rounded.Lock), Destination("Focus", Icons.Outlined.Timer, Icons.Rounded.Timer))

internal fun pageDirection(from: String?,to: String?,pop: Boolean=false): Int {
    val source=destinations.indexOfFirst { it.route==from }
    val target=destinations.indexOfFirst { it.route==to }
    return if(source>=0 && target>=0 && source!=target) {
        if(target>source) 1 else -1
    } else if(pop) -1 else 1
}

@Composable fun UnscrollApp(model: UnscrollViewModel) {
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val p = preferences
    UnscrollTheme(p ?: Preferences()) {
        if (p == null) { Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) { LoadingIndicator() }; return@UnscrollTheme }
        if (!p.onboarded) { OnboardingScreen { model.update(p.copy(onboarded=true)) }; return@UnscrollTheme }
        val nav = rememberNavController()
        val requestedPage by model.requestedPage.collectAsStateWithLifecycle()
        LaunchedEffect(requestedPage) {
            requestedPage?.let { page ->
                nav.navigate(page) {
                    if(page in destinations.map { it.route }) popUpTo("Today") { saveState=true }
                    launchSingleTop=true; restoreState=true
                }
                model.consumePage()
            }
        }
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route ?: "Today"
        var lastRoot by rememberSaveable { mutableStateOf("Today") }
        SideEffect { if(route in destinations.map { it.route }) lastRoot=route }
        val screenMotion = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        val screenFade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val screenOffset = with(LocalDensity.current) { 18.dp.roundToPx() }
        val today by model.today.collectAsStateWithLifecycle()
        val savedRules by model.limits.collectAsStateWithLifecycle()
        val app=LocalContext.current.applicationContext as com.unscroll.app.UnscrollApplication
        val habits by app.habits.settings.collectAsStateWithLifecycle()
        val habitRevision by app.habits.events.collectAsStateWithLifecycle()
        val restricted=remember(savedRules,today,habits,habitRevision) {
            savedRules.flatMap { it.packages() }.toSet().filter { it !in com.unscroll.app.service.protectedPackages(app) && app.habits.breakUntil(it)==null && restrictedApp(it,savedRules,today) }.toSet()
        }
        val busy by model.busy.collectAsStateWithLifecycle()
        val error by model.error.collectAsStateWithLifecycle()
        val messages=remember { SnackbarHostState() }
        LaunchedEffect(error,route) { if(error!=null && route!="Today") messages.showSnackbar(error!!) }
        BoxWithConstraints {
            val expanded = maxWidth >= 720.dp
            val canvas=MaterialTheme.colorScheme.background
            Scaffold(snackbarHost={SnackbarHost(messages)},topBar={
                Box(Modifier.drawWithCache {
                    val fade=32.dp.toPx()
                    val height=size.height+fade
                    val scrim=Brush.verticalGradient(
                        0f to canvas,
                        size.height/height to canvas,
                        (size.height+fade*.25f)/height to canvas.copy(alpha=.85f),
                        (size.height+fade*.5f)/height to canvas.copy(alpha=.5f),
                        (size.height+fade*.75f)/height to canvas.copy(alpha=.15f),
                        1f to canvas.copy(alpha=0f),endY=height)
                    // Extend into the scroll viewport so cards fade underneath the header.
                    onDrawBehind { drawRect(scrim,size=Size(size.width,height)) }
                }) {
                CenterAlignedTopAppBar(
                    colors=TopAppBarDefaults.topAppBarColors(containerColor=Color.Transparent,scrolledContainerColor=Color.Transparent),
                    title={ Crossfade(targetState=route,animationSpec=screenFade,label="Page title") { title ->
                        Text(if(title=="Today") "Daily check-in" else if(title=="App/{package}") "App details" else title,style=MaterialTheme.typography.titleMedium)
                    } },
                    navigationIcon={
                        if(route !in destinations.map { it.route }) IconButton(onClick={nav.popBackStack()}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Back") }
                        else Surface(shape=CircleShape,color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.padding(start=16.dp).size(40.dp)) {
                            Box(contentAlignment=Alignment.Center) { Icon(Icons.Rounded.Spa,null,Modifier.size(22.dp)) }
                        }
                    },
                    actions={
                        if(route=="Today" || route=="Insights") IconButton(onClick=model::refresh,enabled=!busy,
                            modifier=Modifier.semantics { contentDescription=if(busy) "Refreshing usage" else "Refresh usage" }) {
                            if(busy) CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
                            else Icon(Icons.Rounded.Refresh,null)
                        }
                        if(route in destinations.map { it.route }) FilledTonalIconButton(colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),onClick={nav.navigate("Settings")},modifier=Modifier.padding(end=12.dp)) { Icon(Icons.Rounded.Tune,"Settings") } }
                )
                }
            }) { padding ->
                CompositionLocalProvider(LocalContentTopPadding provides 32.dp,LocalContentBottomPadding provides 24.dp) {
                Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                    if(expanded) NavigationRail(containerColor=MaterialTheme.colorScheme.background) { destinations.forEach { d -> NavigationRailItem(selected=route==d.route,onClick={nav.navigate(d.route) { popUpTo("Today") { saveState=true }; launchSingleTop=true; restoreState=true }},icon={Icon(if(route==d.route) d.selectedIcon else d.icon,null)},label={Text(d.route)}) } }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        CompositionLocalProvider(LocalRestrictedApps provides restricted,LocalAppDetails provides { pkg -> nav.navigate("App/${Uri.encode(pkg)}") }) {
                        NavHost(nav,"Today",
                            enterTransition={
                                val direction=pageDirection(initialState.destination.route,targetState.destination.route)
                                fadeIn(screenFade)+slideInHorizontally(screenMotion) { direction*screenOffset }
                            },
                            exitTransition={
                                val direction=pageDirection(initialState.destination.route,targetState.destination.route)
                                fadeOut(screenFade)+slideOutHorizontally(screenMotion) { -direction*screenOffset/2 }
                            },
                            popEnterTransition={
                                val direction=pageDirection(initialState.destination.route,targetState.destination.route,pop=true)
                                fadeIn(screenFade)+slideInHorizontally(screenMotion) { direction*screenOffset }
                            },
                            popExitTransition={
                                val direction=pageDirection(initialState.destination.route,targetState.destination.route,pop=true)
                                fadeOut(screenFade)+slideOutHorizontally(screenMotion) { -direction*screenOffset/2 }
                            }
                        ) {
                            composable("Today") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) { TodayScreen(today,p,error,model::refresh,{nav.navigate("Focus")},{nav.navigate("All apps")},{nav.navigate("Limits")},{nav.navigate("Settings")},{nav.navigate("Insights")}) } }
                            composable("Insights") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) { val week by model.week.collectAsStateWithLifecycle(); val previous by model.previousWeek.collectAsStateWithLifecycle(); val month by model.month.collectAsStateWithLifecycle(); InsightsScreen(week,previous,month,today.available,p.goalMinutes) } }
                            composable("Limits") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) { LimitsScreen(model) } }
                            composable("Focus") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) { FocusScreen(model) } }
                            composable("App/{package}") { screen -> AppDetailsScreen(model,screen.arguments?.getString("package").orEmpty()) }
                            composable("All apps") { AppsScreen(today.apps) }
                            composable("Habits") { HabitScreen(model) }
                            composable("Settings") { SettingsScreen(p,model::update,today.available,{nav.navigate("Widgets")},{nav.navigate("Permission health")},{nav.navigate("Privacy")},{nav.navigate("Data management")},{nav.navigate("Habits")}) }
                            composable("Permission health") { PermissionScreen(today.available) }
                            composable("Widgets") { com.unscroll.app.widget.WidgetScreen() }
                            composable("Privacy") { PrivacyScreen() }
                            composable("Data management") { DataScreen() }
                        }
                        }
                        androidx.compose.animation.AnimatedVisibility(visible=!expanded && route in destinations.map { it.route },
                            modifier=Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom=12.dp),
                            enter=fadeIn(screenFade)+slideInVertically(screenMotion) { it/3 },
                            exit=fadeOut(screenFade)+slideOutVertically(screenMotion) { it/3 }) {
                            NavigationDock(if(route in destinations.map { it.route }) route else lastRoot) { target ->
                                nav.navigate(target) { popUpTo("Today") { saveState=true }; launchSingleTop=true; restoreState=true }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable private fun NavigationDock(route: String,onNavigate: (String)->Unit) {
    val selectedIndex=destinations.indexOfFirst { it.route==route }.coerceAtLeast(0)
    val density=LocalDensity.current
    val spatial=MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effects=MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val colorEffects=MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val selection=updateTransition(selectedIndex,label="Dock selection")
    val position=selection.animateFloat(transitionSpec={ spatial },label="Dock position") { index ->
        with(density) { (index*58).dp.toPx() }
    }
    Surface(shape=CircleShape,color=Color(0xFF201B23),tonalElevation=0.dp,shadowElevation=0.dp) {
        Box(Modifier.padding(6.dp)) {
            Surface(shape=CircleShape,color=MaterialTheme.colorScheme.primaryContainer,
                modifier=Modifier.size(52.dp).graphicsLayer { translationX=position.value }) {}
            Row(Modifier.selectableGroup(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                destinations.forEachIndexed { index,destination ->
                    val selected=destination.route==route
                    val source=remember(destination.route) { MutableInteractionSource() }
                    val scale=pressScale(source)
                    val selectedInk=MaterialTheme.colorScheme.onPrimaryContainer
                    val ink by selection.animateColor(transitionSpec={ colorEffects },label="Dock ink $index") {
                        if(it==index) selectedInk else Color(0xFFD6CEDD)
                    }
                    Surface(selected=selected,interactionSource=source,onClick={onNavigate(destination.route)},
                        modifier=Modifier.size(52.dp).graphicsLayer { scaleX=scale.value; scaleY=scale.value }
                            .semantics { role=Role.Tab; contentDescription=destination.route },
                        shape=CircleShape,color=Color.Transparent,
                        contentColor=ink) {
                        Box(contentAlignment=Alignment.Center) {
                            selection.AnimatedContent(contentKey={it==index},transitionSpec={
                                fadeIn(effects).togetherWith(fadeOut(effects))
                            }) { current ->
                                Icon(if(current==index) destination.selectedIcon else destination.icon,null,Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        Column(Modifier.widthIn(max=680.dp).fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal=16.dp).padding(top=LocalContentTopPadding.current,bottom=LocalContentBottomPadding.current),
            verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
    }
}
@Composable private fun SectionTitle(title: String, action: String? = null,onClick: () -> Unit = {}) { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) { Text(title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f)); if(action!=null) TextButton(shapes=ButtonDefaults.shapes(),onClick=onClick) { Text(action) } } }
@Composable private fun AccessCard() {
    val context = LocalContext.current
    Card(elevation=flatCardElevation(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),shape=MaterialTheme.shapes.large) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.QueryStats,null)
        Text("See your screen time",style=MaterialTheme.typography.titleLarge)
        Text("Connect usage access to see your daily activity. Your data stays on this phone.")
        Button(elevation=null,shapes=ButtonDefaults.shapes(),onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,Uri.parse("package:${context.packageName}")))}) { Text("Connect usage access") }
        Text("Focus sessions work without this permission.",style=MaterialTheme.typography.bodySmall)
    } }
}
@Composable internal fun TodayScreen(data: UsageSnapshot,p: Preferences,error: String?,refresh: () -> Unit,focus: () -> Unit,allApps: () -> Unit,limits: () -> Unit,settings: () -> Unit,insights: () -> Unit) {
    ScreenColumn {
        GoalHero(goalDurationLabel(p.goalMinutes),settings)
        if(error!=null) { Text(error,color=MaterialTheme.colorScheme.error); TextButton(onClick=refresh){Text("Try again")} }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("App monitoring",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
            FilledTonalIconButton(colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),onClick=limits) { Icon(Icons.Rounded.Add,"Add app limit") }
            data.apps.take(3).forEach { AppIcon(it.packageName,it.label) }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            ActionTile("Make time\nto focus","5–120 min sessions",MaterialTheme.colorScheme.secondaryContainer,focus,Modifier.weight(1f),flower=true)
            ActionTile("Set your\napp limits","Daily allowances",MaterialTheme.colorScheme.surfaceContainerHigh,limits,Modifier.weight(1f))
        }
        if(!data.available) AccessCard() else {
            Card(elevation=flatCardElevation(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),shape=MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("Your screen time",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
                        CircleArrow("View usage insights",insights)
                    }
                    Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(durationLabel(data.totalMs),style=MaterialTheme.typography.displayMedium)
                        Text("today",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(bottom=8.dp))
                    }
                    UsageChart(data.hourly,listOf("00","06","12","18","24"),"Hourly app usage. Peak ${durationLabel(data.hourly.maxOrNull() ?: 0)}.")
                    Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=CircleShape) {
                        Text(goalStatusLabel(p.goalMinutes*60_000L-data.totalMs),
                            style=MaterialTheme.typography.labelMedium,modifier=Modifier.padding(horizontal=14.dp,vertical=8.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Metric("Unlocks",data.unlocks.toString(),Modifier.weight(1f))
                Metric("App openings",data.apps.sumOf { it.openings }.toString(),Modifier.weight(1f))
            }
            SectionTitle("Most used apps","See all",allApps)
            if(data.apps.isEmpty()) EmptyState("No activity yet","App activity will appear here after your next refresh.")
            AppList(data.apps.take(4))
            InfoDisclosure("About your usage","Usage time and opening counts are estimates. Missing Android events and multi-window use can affect totals.")
        }
    }
}
@Composable private fun Metric(label: String,value: String,modifier: Modifier=Modifier) { Surface(modifier=modifier,shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceContainer) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(value,style=MaterialTheme.typography.headlineMedium); Text(label,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant) } } }
@Composable private fun AppRow(app: AppUsage) {
    val open=LocalAppDetails.current
    ListItem(modifier=Modifier.clickable { open(app.packageName) },headlineContent={Text(app.label,style=MaterialTheme.typography.titleMedium)},
        supportingContent={Text("${app.openings} estimated openings",style=MaterialTheme.typography.bodySmall)},
        leadingContent={AppIcon(app.packageName,app.label)},
        trailingContent={Text(durationLabel(app.durationMs),style=MaterialTheme.typography.titleMedium)},
        colors=ListItemDefaults.colors(containerColor=Color.Transparent))
}
@Composable private fun AppList(apps: List<AppUsage>) {
    if(apps.isNotEmpty()) Surface(color=MaterialTheme.colorScheme.surfaceContainer,shape=MaterialTheme.shapes.large) {
        Column { apps.forEach { AppRow(it) } }
    }
}
@Composable private fun EmptyState(title: String,body: String) { Column(Modifier.fillMaxWidth().padding(vertical=24.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(title,style=MaterialTheme.typography.titleLarge); Text(body,color=MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun InsightsScreen(week: List<Pair<LocalDate,UsageSnapshot>>,previous: List<Pair<LocalDate,UsageSnapshot>>,month: List<Pair<LocalDate,UsageSnapshot>>,available: Boolean,goal: Int) {
    ScreenColumn {
        PageBanner("A little perspective.","Your week, one day at a time.",MaterialTheme.colorScheme.tertiaryContainer)
        if(!available) AccessCard() else {
            val allDays=(month+week).associateBy { it.first }
            var selectedDay by remember(month) { mutableStateOf(LocalDate.now()) }
            val selectedWeek=(0..6).map { selectedDay?.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY))?.plusDays(it.toLong()) }
                .mapNotNull { date -> date?.let { d -> d to (allDays[d]?.second ?: UsageSnapshot()) } }
            val days=selectedWeek.filter { it.first<=LocalDate.now() && it.second.available && it.second.historyAvailable }
            val average=if(days.isEmpty()) 0L else days.sumOf { it.second.totalMs }/days.size
            val selectedSnapshot=selectedDay?.let { date -> allDays[date]?.second }
            val selectedApps=selectedSnapshot?.apps.orEmpty().sortedByDescending { it.durationMs }.take(7)
            ContentPanel {
                Text("${selectedWeek.first().first.format(DateTimeFormatter.ofPattern("d MMM"))} – ${selectedWeek.last().first.format(DateTimeFormatter.ofPattern("d MMM"))}",style=MaterialTheme.typography.titleLarge)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    month.forEach { (date,snapshot) ->
                        Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(date.format(DateTimeFormatter.ofPattern("EE")),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            ChoicePill(date.dayOfMonth.toString(),date==selectedDay,{ if(date<=LocalDate.now()) selectedDay=date },Modifier.width(48.dp))
                            if(snapshot.historyAvailable) Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                        }
                    }
                }
                Text("Selected day · app time",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(selectedApps.isNotEmpty()) UsageChart(selectedApps.map { it.durationMs },selectedApps.mapIndexed { index,_ -> (index+1).toString() },
                    selectedApps.joinToString { "${it.label}: ${durationLabel(it.durationMs)}" })
            }
            selectedDay?.let { date ->
                val snapshot=(month+week).firstOrNull { it.first==date }?.second
                ContentPanel {
                    Text(date.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),style=MaterialTheme.typography.titleLarge)
                    when {
                        snapshot==null || !snapshot.available || !snapshot.historyAvailable -> EmptyState("No app history for this day","Android hasn’t provided these app details.")
                        snapshot.apps.isEmpty() -> EmptyState("No app usage recorded","No foreground app usage was recorded on this day.")
                        else -> {
                            Text("${durationLabel(snapshot.totalMs)} total",style=MaterialTheme.typography.headlineMedium)
                            val ordered=snapshot.apps.sortedByDescending { it.durationMs }
                            var showAll by remember(date) { mutableStateOf(false) }
                            AppList(if(showAll) ordered else ordered.take(3))
                            if(ordered.size>3) TextButton(onClick={showAll=!showAll}) { Text(if(showAll) "Show less" else "Show all ${ordered.size} apps") }
                        }
                    }
                }
            }
            ContentPanel {
                Text("Daily average",style=MaterialTheme.typography.titleLarge)
                Text(durationLabel(average),style=MaterialTheme.typography.displayMedium)
                UsageChart(selectedWeek.map { it.second.totalMs },selectedWeek.map { it.first.format(DateTimeFormatter.ofPattern("EE")) },
                    selectedWeek.joinToString { "${it.first}: ${durationLabel(it.second.totalMs)}" })
                Text("${days.size} of ${selectedWeek.count { it.first<=LocalDate.now() }} elapsed days recorded",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            WeeklyComparison(week,previous)
            WeeklyHabitReview(week,previous,goal)
            val peak=week.flatMap { it.second.hourly.withIndex().toList() }.groupBy { it.index }.maxByOrNull { it.value.sumOf { v -> v.value } }
            if(peak!=null && peak.value.sumOf { it.value }>0) ContentPanel(color=MaterialTheme.colorScheme.primaryContainer) {
                Text("Your busiest hour",style=MaterialTheme.typography.titleMedium)
                Text("${peak.key}:00",style=MaterialTheme.typography.headlineLarge)
                Text("A good time to plan a little breathing room.",style=MaterialTheme.typography.bodyMedium)
            }
            SectionTitle("Apps taking your time")
            val apps=week.flatMap { it.second.apps }.groupBy { it.packageName }.map { (_,apps) ->
                apps.first().copy(durationMs=apps.sumOf { it.durationMs },openings=apps.sumOf { it.openings })
            }.sortedByDescending { it.durationMs }.take(5)
            if(apps.isEmpty()) EmptyState("No activity yet","Your app breakdown will appear here when Android has usage data.")
            AppList(apps)
            InfoDisclosure("About these numbers","Daily averages include today’s partial day. Android retains a limited event history; an empty day may mean no retained data rather than zero usage.")
        }
    }
}
@Composable private fun AppsScreen(apps: List<AppUsage>) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal=24.dp).padding(top=LocalContentTopPadding.current)) {
        AppSearchField(query,{query=it})
        val filtered=apps.filter { matchesAppSearch(it,query) }
        if(filtered.isEmpty()) EmptyState(if(query.isBlank()) "No usage yet" else "No matching apps",if(query.isBlank()) "App activity appears here after usage access is connected." else "Try another app name.")
        LazyColumn(Modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer)) { items(filtered,key={it.packageName}) { Box(Modifier.animateItem(fadeInSpec=AppMotion.fastEffectsSpec(),placementSpec=AppMotion.defaultSpatialSpec(),fadeOutSpec=AppMotion.fastEffectsSpec())) { AppRow(it) } } }
    }
}

@Composable private fun FocusScreen(model: UnscrollViewModel) {
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val apps by model.installed.collectAsStateWithLifecycle()
    var choosingApps by rememberSaveable { mutableStateOf(false) }
    val clock by model.clock.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(clock) { now=SystemClock.elapsedRealtime(); while(clock.running) { delay(1000); now=SystemClock.elapsedRealtime() } }
    val remaining=clock.remaining(now,model.boot)
    LaunchedEffect(remaining,clock.running) { if(clock.running && remaining==0L) model.finishFocus(true) }
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    val active=clock.remainingMs>0
    ScreenColumn {
        ContentPanel(color=MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(if(active) "One thing at a time." else "A little time for you.",style=MaterialTheme.typography.headlineMedium)
                    Text(if(active) if(clock.running) "Focusing" else "Paused" else "Choose your quiet time",style=MaterialTheme.typography.bodyMedium)
                }
                Flower(Modifier.size(76.dp,88.dp),active=active && clock.running)
            }
            val focusEffects=MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(active,transitionSpec={
                fadeIn(focusEffects).togetherWith(fadeOut(focusEffects)).using(null)
            },label="Focus session state") { sessionActive ->
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            if(sessionActive) {
                Text("%02d:%02d".format(remaining/60_000,(remaining/1000)%60),style=MaterialTheme.typography.displayLarge,
                    modifier=Modifier.fillMaxWidth().padding(vertical=24.dp),textAlign=TextAlign.Center)
                Button(colors=cardButtonColors(),elevation=null,shapes=ButtonDefaults.shapes(),onClick=model::toggleFocus,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) {
                    AnimatedContent(clock.running,transitionSpec={fadeIn(focusEffects).togetherWith(fadeOut(focusEffects))},label="Focus action") { running ->
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Icon(if(running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,null)
                            Spacer(Modifier.width(8.dp)); Text(if(running) "Pause session" else "Resume session")
                        }
                    }
                }
                TextButton(colors=ButtonDefaults.textButtonColors(contentColor=LocalContentColor.current),onClick={model.finishFocus(false)},modifier=Modifier.align(Alignment.CenterHorizontally)) { Text("End session") }
            } else {
                Box(Modifier.padding(vertical=16.dp)) {
                    MinuteStepper(minutes,5..120,5,"focus duration",{minutes=it},display=minutes.toString(),unit="minutes",valueStyle=MaterialTheme.typography.displayLarge)
                }
                Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(25,50,90).forEach { value -> ChoicePill("$value min",minutes==value,{minutes=value},Modifier.weight(1f)) }
                }
                Button(colors=cardButtonColors(),elevation=null,shapes=ButtonDefaults.shapes(),onClick={model.startFocus(minutes)},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) {
                    Icon(Icons.Rounded.PlayArrow,null); Spacer(Modifier.width(8.dp)); Text("Begin focus")
                }
            }
            }
            }
        }
        preferences?.let { p ->
            ContentPanel {
                Text(if(p.focusApps.isEmpty()) "Timer only" else "${p.focusApps.size} focus apps selected",style=MaterialTheme.typography.titleMedium)
                TextButton(enabled=!active,onClick={choosingApps=true}) { Text("Choose focus apps") }
                if(p.focusApps.isNotEmpty() && !blockingEnabled()) Text("Connect blocking in Limits to restrict these apps.",style=MaterialTheme.typography.bodySmall)
                if(active) Text("End this session to change its app selection.",style=MaterialTheme.typography.bodySmall)
            }
        }
        InfoDisclosure("About focus sessions","Your timer continues outside Unscroll. Selected apps are blocked while the timer runs; pausing releases the focus restriction. Other limits still apply. Optional completion reminders are in Settings.")
        SectionTitle("Time well spent")
        if(history.isEmpty()) ContentPanel {
            Text("Your first moment awaits",style=MaterialTheme.typography.titleMedium)
            Text("Finish a session to start your history.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(history.isNotEmpty()) Surface(color=MaterialTheme.colorScheme.surfaceContainer,shape=MaterialTheme.shapes.large) { Column {
        history.take(10).forEach { session ->
            ListItem(headlineContent={Text(session.label)},supportingContent={Text(java.time.Instant.ofEpochMilli(session.endedAt).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM, HH:mm")))},
                trailingContent={Text(durationLabel(session.durationMs))},leadingContent={Icon(Icons.Rounded.CheckCircle,null)},
                colors=ListItemDefaults.colors(containerColor=Color.Transparent))
        }
        } }
    }
    if(choosingApps) preferences?.let { p -> AppSelectionSheet(apps,p.focusApps,{choosingApps=false}) { model.update(p.copy(focusApps=it)); choosingApps=false } }

}
@Composable private fun SettingsScreen(p: Preferences,update: (Preferences)->Unit,usage: Boolean,widgets: () -> Unit,health: () -> Unit,privacy: () -> Unit,data: () -> Unit,habits: () -> Unit) {
    ScreenColumn {
        ContentPanel {
            Text("Make it yours",style=MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("system","light","dark").forEach { mode ->
                    ChoicePill(mode.replaceFirstChar(Char::uppercase),p.theme==mode,{update(p.copy(theme=mode))},Modifier.weight(1f))
                }
            }
            PreferenceSwitch("Wallpaper colors","Use your phone’s palette",p.dynamic){update(p.copy(dynamic=it))}
            PreferenceSwitch("True black","Black canvas in dark mode",p.trueBlack){update(p.copy(trueBlack=it))}
        }
        ContentPanel(color=MaterialTheme.colorScheme.tertiaryContainer) {
            Text("Daily goal",style=MaterialTheme.typography.titleLarge)
            MinuteStepper(p.goalMinutes,30..480,30,"daily goal",{update(p.copy(goalMinutes=it))},
                unit="of screen time per day",valueStyle=MaterialTheme.typography.displayMedium)
            Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf(120,180,240).forEach { value ->
                    ChoicePill(goalDurationLabel(value),p.goalMinutes==value,{update(p.copy(goalMinutes=value))},Modifier.weight(1f))
                }
            }
        }
        ReminderSettings(p,update)
        ContentPanel {
            SettingsLink("Habits & safety",Icons.Rounded.SelfImprovement,habits,"Opening pauses, breaks and bedtime")
            SettingsLink("Home-screen widgets",Icons.Rounded.Widgets,widgets,"Usage and focus at a glance")
            SettingsLink("Permissions",Icons.Rounded.VerifiedUser,health,if(usage) "Usage access connected" else "Usage access not connected")
            SettingsLink("Privacy",Icons.Rounded.Lock,privacy,"How your data stays on this phone")
            SettingsLink("Backups & data",Icons.Rounded.Storage,data,"Export, restore or start fresh")
        }
        Text("Unscroll 0.1.0",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.align(Alignment.CenterHorizontally).padding(8.dp))
    }
}
@Composable internal fun blockingEnabled(): Boolean {
    val context=LocalContext.current
    val enabled=Settings.Secure.getString(context.contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    return enabled.split(':').any { it.contains("${context.packageName}/") && it.contains("BlockingService") }
}
@Composable private fun PermissionScreen(usage: Boolean) {
    val context=LocalContext.current
    val blocking=blockingEnabled()
    ScreenColumn {
        PageBanner("You’re in control.","Connect only what you need.",MaterialTheme.colorScheme.primaryContainer)
        ContentPanel {
            Text("Usage access",style=MaterialTheme.typography.titleLarge)
            Text(if(usage) "Connected" else "Not connected",style=MaterialTheme.typography.labelLarge)
            Text("Needed for real app-time insights and daily limits.",style=MaterialTheme.typography.bodyMedium)
            Button(elevation=null,onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}) {Text("Manage usage access")}
        }
        ContentPanel {
            Text("App blocking",style=MaterialTheme.typography.titleLarge)
            Text(if(blocking) "Enabled" else "Off",style=MaterialTheme.typography.labelLarge)
            Text("Optional. Set it up from Limits after reviewing the disclosure.",style=MaterialTheme.typography.bodyMedium)
            Text("To turn it off, open Android Settings → Accessibility → Unscroll app blocking. Unscroll and system settings stay accessible.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LauncherRestrictionSettings()
    }
}
@Composable private fun PrivacyScreen() { ScreenColumn {
    PageBanner("Private stays private.","No account. No tracking.",MaterialTheme.colorScheme.tertiaryContainer)
    ContentPanel {
        Text("On this phone",style=MaterialTheme.typography.titleLarge)
        Text("Your app usage, limits, preferences and focus history live in this phone’s private app storage. There is no server, analytics SDK or Internet permission.",style=MaterialTheme.typography.bodyMedium)
        Text("Permissions",style=MaterialTheme.typography.titleMedium)
        Text("Usage access supplies app activity events. Optional Accessibility access receives package/window changes only. Unscroll never requests screen content, passwords, messages or screenshots.",style=MaterialTheme.typography.bodyMedium)
    }
    ContentPanel {
        Text("Backups & deletion",style=MaterialTheme.typography.titleLarge)
        Text("Android cloud backup is disabled. Data management lets you save a JSON backup, restore, export CSV or delete local data. Backups are unencrypted; store them privately.",style=MaterialTheme.typography.bodyMedium)
        Text("Android retains separate usage events and may provide them again after local history deletion.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text("Usage totals and openings are estimates. Blocking relies on Android permissions and can always be disabled. This preview has not been certified for Google Play distribution.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
} }

// Fixtures are confined to previews; production dashboards always use Android usage data.
@androidx.compose.ui.tooling.preview.Preview(name="Today · Material",showBackground=true,widthDp=412,heightDp=915)
@Composable private fun TodayPreview() {
    UnscrollTheme(Preferences(dynamic=false)) {
        Surface { TodayScreen(UsageSnapshot(listOf(AppUsage("preview.social","Social",72*60_000L,18),AppUsage("preview.video","Video",54*60_000L,7)),List(24) { hour -> if(hour in 8..18) (hour%4)*15*60_000L else 0L },48,true),Preferences(),null,{},{},{},{},{},{}) }
    }
}
@androidx.compose.ui.tooling.preview.Preview(name="Today · true black",showBackground=true,widthDp=412,heightDp=915)
@Composable private fun DarkTodayPreview() {
    UnscrollTheme(Preferences(dynamic=false,theme="dark",trueBlack=true)) {
        Surface { TodayScreen(UsageSnapshot(available=true),Preferences(),null,{},{},{},{},{},{}) }
    }
}
