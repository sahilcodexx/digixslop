@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.ui.text.font.FontWeight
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
internal val LocalQuickLock=staticCompositionLocalOf<((String)->Unit)?> { null }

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
        val safePackages by model.safePackages.collectAsStateWithLifecycle()
        val app=LocalContext.current.applicationContext as com.unscroll.app.UnscrollApplication
        val habits by app.habits.settings.collectAsStateWithLifecycle()
        val habitRevision by app.habits.events.collectAsStateWithLifecycle()
        val restricted=remember(savedRules,today,habits,habitRevision,safePackages) {
            savedRules.flatMap { it.packages() }.toSet().filter { it !in safePackages && app.habits.breakUntil(it)==null && restrictedApp(it,savedRules,today) }.toSet()
        }
        val busy by model.busy.collectAsStateWithLifecycle()
        val error by model.error.collectAsStateWithLifecycle()
        var quickLimitPkg by rememberSaveable { mutableStateOf<String?>(null) }
        val installedApps by model.installed.collectAsStateWithLifecycle()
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
                    title={
                        val titleText=when(route) { "App/{package}" -> "App details"; else -> route }
                        val titleEffects=MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        val titleSlide=MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
                        AnimatedContent(targetState=titleText,transitionSpec={
                            (fadeIn(titleEffects)+slideInVertically(titleSlide) { it/3 })
                                .togetherWith(fadeOut(titleEffects)+slideOutVertically(titleSlide) { -it/3 })
                        },label="Page title") { title ->
                            Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                        }
                    },
                    navigationIcon={
                        if(route !in destinations.map { it.route }) FilledTonalIconButton(
                            shapes=IconButtonDefaults.shapes(),
                            colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),
                            onClick={nav.popBackStack()},
                            modifier=Modifier.padding(start=12.dp)
                        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Back") }
                        else Surface(shape=CircleShape,color=MaterialTheme.colorScheme.primaryContainer,contentColor=MaterialTheme.colorScheme.onPrimaryContainer,modifier=Modifier.padding(start=16.dp).size(40.dp)) {
                            Box(contentAlignment=Alignment.Center) {
                                Text("d",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                            }
                        }
                    },
                    actions={
                        if(route=="Today" || route=="Insights") {
                            val spin=if(busy) {
                                val t=rememberInfiniteTransition(label="Refresh spin")
                                t.animateFloat(0f,360f,infiniteRepeatable(tween(900,easing=LinearEasing),RepeatMode.Restart),label="Refresh angle").value
                            } else 0f
                            FilledTonalIconButton(
                                shapes=IconButtonDefaults.shapes(),
                                colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),
                                onClick={model.refresh(true)},
                                enabled=!busy,
                                modifier=Modifier.padding(end=4.dp).semantics { contentDescription=if(busy) "Refreshing usage" else "Refresh usage" }
                            ) {
                                Icon(Icons.Rounded.Refresh,null,Modifier.graphicsLayer { rotationZ=spin })
                            }
                        }
                        if(route in destinations.map { it.route }) FilledTonalIconButton(
                            shapes=IconButtonDefaults.shapes(),
                            colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),
                            onClick={nav.navigate("Settings")},
                            modifier=Modifier.padding(end=12.dp)
                        ) { Icon(Icons.Rounded.Tune,"Settings") }
                    }
                )
                }
            }) { padding ->
                CompositionLocalProvider(LocalContentTopPadding provides 32.dp,LocalContentBottomPadding provides 24.dp) {
                Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                    if(expanded) NavigationRail(containerColor=MaterialTheme.colorScheme.background) { destinations.forEach { d -> NavigationRailItem(selected=route==d.route,onClick={nav.navigate(d.route) { popUpTo("Today") { saveState=true }; launchSingleTop=true; restoreState=true }},icon={Icon(if(route==d.route) d.selectedIcon else d.icon,null)},label={Text(d.route)}) } }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        CompositionLocalProvider(LocalRestrictedApps provides restricted,LocalAppDetails provides { pkg -> nav.navigate("App/${Uri.encode(pkg)}") },LocalQuickLock provides { pkg -> quickLimitPkg=pkg }) {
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
                            composable("Today") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) {
                                val clock by model.clock.collectAsStateWithLifecycle()
                                val focusActive=clock.remainingMs>0 && clock.running
                                val scheduledFocus=focusScheduleRule(p)?.takeIf { it.schedule?.contains(java.time.ZonedDateTime.now())==true }
                                TodayScreen(today,p,error,model::refresh,{nav.navigate("Focus")},{nav.navigate("All apps")},{nav.navigate("Limits")},{nav.navigate("Settings")},{nav.navigate("Insights")},
                                    busy=busy,focusLabel=when {
                                        focusActive -> "Focus active · ${durationLabel(clock.remaining(SystemClock.elapsedRealtime(),model.boot))} left"
                                        scheduledFocus!=null -> "Scheduled focus until ${"%02d:%02d".format(p.focusScheduleEnd/60,p.focusScheduleEnd%60)}"
                                        else -> null
                                    })
                            } }
                            composable("Insights") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) { InsightsScreen(model,today.available,p.goalMinutes) } }
                            composable("Limits") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) { LimitsScreen(model) } }
                            composable("Focus") { CompositionLocalProvider(LocalContentBottomPadding provides if(expanded) 24.dp else 112.dp) { FocusScreen(model) } }
                            composable("App/{package}") { screen -> AppDetailsScreen(model,screen.arguments?.getString("package").orEmpty()) }
                            composable("All apps") { AppsScreen(today.apps) }
                            composable("Habits") { HabitScreen(model) }
                            composable("Settings") { SettingsScreen(p,model::update,today.available,{nav.navigate("Widgets")},{nav.navigate("Permission health")},{nav.navigate("Privacy")},{nav.navigate("Data management")},{nav.navigate("Habits")}) }
                            composable("Permission health") { PermissionScreen(today.available) }
                            composable("Widgets") { com.unscroll.app.widget.WidgetScreen() }
                            composable("Privacy") { PrivacyScreen() }
                            composable("Data management") { DataScreen(model) }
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
                quickLimitPkg?.let { pkg ->
                    val existing=individualAppLimit(savedRules,pkg)
                    LimitEditor(existing,installedApps,model,{quickLimitPkg=null},setOf(pkg),"DAILY",simple=true,saved={quickLimitPkg=null})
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
                    val selectedInk=MaterialTheme.colorScheme.onPrimaryContainer
                    val ink by selection.animateColor(transitionSpec={ colorEffects },label="Dock ink $index") {
                        if(it==index) selectedInk else Color(0xFFD6CEDD)
                    }
                    Surface(selected=selected,onClick={onNavigate(destination.route)},
                        modifier=Modifier.size(52.dp)
                            .semantics { role=Role.Tab; contentDescription=destination.route },
                        shape=CircleShape,color=Color.Transparent,
                        contentColor=ink) {
                        val iconPop by selection.animateFloat(transitionSpec={ spatial },label="Dock icon scale $index") {
                            if(it==index) 1.08f else 0.94f
                        }
                        Box(contentAlignment=Alignment.Center) {
                            selection.AnimatedContent(contentKey={it==index},transitionSpec={
                                (fadeIn(effects)+scaleIn(spatial,initialScale=.78f))
                                    .togetherWith(fadeOut(effects)+scaleOut(spatial,targetScale=.78f))
                            }) { current ->
                                Icon(if(current==index) destination.selectedIcon else destination.icon,null,
                                    Modifier.size(24.dp).graphicsLayer { scaleX=iconPop; scaleY=iconPop })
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
@Composable internal fun SectionTitle(title: String, action: String? = null,onClick: () -> Unit = {}) { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) { Text(title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f)); if(action!=null) TextButton(shapes=ButtonDefaults.shapes(),onClick=onClick) { Text(action) } } }
@Composable internal fun AccessCard() {
    val context = LocalContext.current
    Card(elevation=flatCardElevation(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),shape=MaterialTheme.shapes.large) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.QueryStats,null)
        Text("See your screen time",style=MaterialTheme.typography.titleLarge)
        Text("Connect usage access to see your daily activity. Your data stays on this phone.")
        Button(elevation=null,shapes=ButtonDefaults.shapes(),onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,Uri.parse("package:${context.packageName}")))}) { Text("Connect usage access") }
        Text("Focus sessions work without this permission.",style=MaterialTheme.typography.bodySmall)
    } }
}
@Composable internal fun TodayScreen(data: UsageSnapshot,p: Preferences,error: String?,refresh: () -> Unit,focus: () -> Unit,allApps: () -> Unit,limits: () -> Unit,settings: () -> Unit,insights: () -> Unit,busy: Boolean=false,focusLabel: String?=null) {
    PullToRefreshBox(isRefreshing=busy,onRefresh=refresh) {
    ScreenColumn {
        focusLabel?.let { label ->
            Surface(onClick=focus,shape=CircleShape,color=MaterialTheme.colorScheme.secondaryContainer,modifier=Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Timer,null,Modifier.size(18.dp))
                    Text(label,style=MaterialTheme.typography.labelLarge,modifier=Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward,null,Modifier.size(18.dp))
                }
            }
        }
        val goalProgress=if(data.available && p.goalMinutes>0) data.totalMs.toFloat()/(p.goalMinutes*60_000f) else null
        val remainingMs=p.goalMinutes*60_000L-data.totalMs
        val heroStatus=if(!data.available) null else when {
            remainingMs<0L -> "${durationLabel(-remainingMs)} over goal"
            remainingMs==0L -> "Goal reached"
            remainingMs<60_000L -> "<1m left today"
            else -> "${durationLabel(remainingMs)} left today"
        }
        GoalHero(
            goal=goalDurationLabel(p.goalMinutes),
            onClick=settings,
            progress=goalProgress,
            screenTimeLabel=if(data.available) durationLabel(data.totalMs) else null,
            statusLabel=heroStatus
        )
        if(error!=null) { Text(error,color=MaterialTheme.colorScheme.error); TextButton(onClick=refresh){Text("Try again")} }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("App monitoring",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
            FilledTonalIconButton(shapes=IconButtonDefaults.shapes(),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),onClick=limits) { Icon(Icons.Rounded.Add,"Add app limit") }
            data.apps.take(3).forEach { AppIcon(it.packageName,it.label) }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            ActionTile("Make time\nto focus","5–120 min sessions",MaterialTheme.colorScheme.secondaryContainer,focus,Modifier.weight(1f),flower=true)
            ActionTile("Set your\napp limits","Daily allowances",MaterialTheme.colorScheme.surfaceContainerHigh,limits,Modifier.weight(1f))
        }
        if(!data.available) AccessCard() else {
            Card(elevation=flatCardElevation(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),shape=MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                            Text("Today by hour",style=MaterialTheme.typography.titleMedium)
                            val peakMs=data.hourly.maxOrNull() ?: 0L
                            if(peakMs>0L) Text("Peak ${durationLabel(peakMs)}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        CircleArrow("View usage insights",insights)
                    }
                    UsageChart(data.hourly,listOf("00","06","12","18","24"),"Hourly app usage. Peak ${durationLabel(data.hourly.maxOrNull() ?: 0)}.")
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
}
@Composable private fun Metric(label: String,value: String,modifier: Modifier=Modifier) { Surface(modifier=modifier,shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceContainer) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(value,style=MaterialTheme.typography.headlineMedium); Text(label,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant) } } }
@Composable private fun AppRow(app: AppUsage) {
    val open=LocalAppDetails.current
    val quickLock=LocalQuickLock.current
    val locked=app.packageName in LocalRestrictedApps.current
    ListItem(modifier=Modifier.clickable { open(app.packageName) },headlineContent={Text(app.label,style=MaterialTheme.typography.titleMedium)},
        supportingContent={Text("${app.openings} opens",style=MaterialTheme.typography.bodySmall)},
        leadingContent={AppIcon(app.packageName,app.label)},
        trailingContent={
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(durationLabel(app.durationMs),style=MaterialTheme.typography.titleMedium)
                if(quickLock!=null) IconButton(shapes=IconButtonDefaults.shapes(),onClick={quickLock(app.packageName)},modifier=Modifier.size(36.dp)) {
                    Icon(if(locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,"Limit ${app.label}",Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        colors=ListItemDefaults.colors(containerColor=Color.Transparent))
}
@Composable internal fun AppList(apps: List<AppUsage>) {
    if(apps.isNotEmpty()) Surface(color=MaterialTheme.colorScheme.surfaceContainer,shape=MaterialTheme.shapes.large) {
        Column {
            apps.forEachIndexed { index,app ->
                AppRow(app)
                if(index<apps.lastIndex) HorizontalDivider(Modifier.padding(start=76.dp,end=16.dp),color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.35f))
            }
        }
    }
}
@Composable internal fun EmptyState(title: String,body: String) { Column(Modifier.fillMaxWidth().padding(vertical=24.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(title,style=MaterialTheme.typography.titleLarge); Text(body,color=MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun AppsScreen(apps: List<AppUsage>) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered=apps.filter { matchesAppSearch(it,query) }
    Column(
        Modifier.fillMaxSize().padding(horizontal=16.dp).padding(top=LocalContentTopPadding.current),
        verticalArrangement=Arrangement.spacedBy(12.dp)
    ) {
        AppSearchField(query,{query=it})
        if(filtered.isEmpty()) {
            EmptyState(if(query.isBlank()) "No usage yet" else "No matching apps",if(query.isBlank()) "App activity appears here after usage access is connected." else "Try another app name.")
        } else {
            LazyColumn(
                modifier=Modifier.fillMaxWidth().weight(1f).padding(bottom=LocalContentBottomPadding.current).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer),
                contentPadding=PaddingValues(vertical=4.dp)
            ) {
                items(filtered.size,key={filtered[it].packageName}) { index ->
                    val app=filtered[index]
                    Column(Modifier.animateItem(fadeInSpec=AppMotion.fastEffectsSpec(),placementSpec=AppMotion.defaultSpatialSpec(),fadeOutSpec=AppMotion.fastEffectsSpec())) {
                        AppRow(app)
                        if(index<filtered.lastIndex) HorizontalDivider(Modifier.padding(start=76.dp,end=16.dp),color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.35f))
                    }
                }
            }
        }
    }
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
        Text("digixslop 0.1.0",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.align(Alignment.CenterHorizontally).padding(8.dp))
    }
}
@Composable internal fun blockingEnabled(): Boolean = com.unscroll.app.service.isBlockingServiceEnabled(LocalContext.current)
@Composable private fun StatusRow(icon: ImageVector,title: String,detail: String?=null) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Icon(icon,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title,style=MaterialTheme.typography.titleMedium)
            detail?.let { Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
@Composable private fun PermissionScreen(usage: Boolean) {
    val context=LocalContext.current
    val blocking=blockingEnabled()
    ScreenColumn {
        PageBanner("You’re in control.","Connect only what you need.",MaterialTheme.colorScheme.primaryContainer)
        ContentPanel {
            StatusRow(if(usage) Icons.Rounded.CheckCircle else Icons.Rounded.QueryStats,"Usage access",if(usage) "Connected" else "Off · needed for stats & daily limits")
            Button(elevation=null,onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}) {Text("Manage usage access")}
        }
        ContentPanel {
            StatusRow(if(blocking) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,"App blocking",if(blocking) "Enabled" else "Off · optional")
            Text("Manage in Android Settings → Accessibility → digixslop app blocking.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LauncherRestrictionSettings()
    }
}
@Composable private fun PrivacyScreen() { ScreenColumn {
    PageBanner("Private stays private.","No account. No tracking.",MaterialTheme.colorScheme.tertiaryContainer)
    ContentPanel {
        StatusRow(Icons.Rounded.PhoneAndroid,"On-device storage","No server, analytics, or Internet permission")
        StatusRow(Icons.Rounded.VisibilityOff,"No screen content","Package changes only — no texts or passwords")
        StatusRow(Icons.Rounded.CloudOff,"Cloud backup off","Local JSON/CSV backups are unencrypted")
    }
    InfoDisclosure("How permissions & deletion work","Usage access supplies app activity events. Optional Accessibility access sees package/window changes only. Android retains its own recent events and may restore deleted local history on refresh. Totals are estimates.")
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
