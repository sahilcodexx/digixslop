@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.service.BlockingService

@Composable internal fun OnboardingScreen(finish: ()->Unit) {
    val context=LocalContext.current
    val app=context.applicationContext as UnscrollApplication
    var page by rememberSaveable { mutableIntStateOf(0) }
    var disclosure by rememberSaveable { mutableStateOf(false) }
    var resumed by remember { mutableIntStateOf(0) }
    val lifecycle=LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_RESUME) resumed++ }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    val usage=remember(resumed) { app.usage.hasAccess() }
    val blocking=remember(resumed) {
        Settings.Secure.getString(context.contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            .split(':').any { ComponentName.unflattenFromString(it)==ComponentName(context,BlockingService::class.java) }
    }
    BackHandler(page>0) { page-- }
    val effects=MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val spatial=MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val titles=listOf("Less scrolling.\nMore living.","See where\nyour time goes.","Pause the apps\nyou choose.","Your time.\nYour privacy.")
    val descriptions=listOf(
        "A clearer picture of your habits, one day at a time.",
        "Connect usage access to view your daily app activity.",
        "Set app limits and get a gentle stop when time is up.",
        "Your history stays on this phone. No account or ads.")
    val icons=listOf(Icons.Rounded.SelfImprovement,Icons.Rounded.Insights,Icons.Rounded.Lock,Icons.Rounded.Shield)
    Scaffold(bottomBar={
        Column(Modifier.fillMaxWidth().animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).navigationBarsPadding().padding(horizontal=24.dp,vertical=16.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically,
                modifier=Modifier.semantics { contentDescription="Step ${page+1} of 4" }) {
                repeat(4) { index ->
                    val width by animateDpAsState(if(index==page) 24.dp else 7.dp,MaterialTheme.motionScheme.fastSpatialSpec(),label="Onboarding step")
                    Surface(Modifier.size(width,7.dp),shape=CircleShape,
                        color=if(index==page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant) {}
                }
            }
            val needsUsage=page==1 && !usage
            val needsBlocking=page==2 && !blocking
            Button(elevation=null,shapes=ButtonDefaults.shapes(),modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),onClick={
                when {
                    needsUsage -> context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    needsBlocking -> disclosure=true
                    page<3 -> page++
                    else -> finish()
                }
            }) { Text(when { needsUsage -> "Connect usage access"; needsBlocking -> "Enable app blocking"; page==3 -> "Find your balance"; else -> "Continue" }) }
            Text(if(page==1 || page==2) "You can skip this and connect later." else "No account. No ads.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center,modifier=Modifier.heightIn(min=32.dp))
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(enabled=page>0,onClick={page--}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Previous step") }
                Text("Unscroll",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,textAlign=TextAlign.Center)
                TextButton(onClick={if(page<3) page++ else finish()}) { Text(if(page<3) "Skip" else "Done") }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val bodyHeight=(maxHeight-32.dp).coerceAtLeast(0.dp)
            val illustrationSize=(maxHeight*.38f).coerceIn(156.dp,236.dp)
            AnimatedContent(page,modifier=Modifier.fillMaxSize(),transitionSpec={
                val direction=if(targetState>initialState) 1 else -1
                (fadeIn(effects)+slideInHorizontally(spatial) { direction*it/12 })
                    .togetherWith(fadeOut(effects)+slideOutHorizontally(spatial) { -direction*it/12 })
            },label="Onboarding page") { step ->
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=16.dp).heightIn(min=bodyHeight),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceBetween) {
                    Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(titles[step],style=MaterialTheme.typography.headlineLarge.copy(fontWeight=FontWeight.Normal),textAlign=TextAlign.Center)
                    Text(descriptions[step],style=MaterialTheme.typography.bodyLarge,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MaterialEmblem(icons[step],Modifier.padding(vertical=12.dp).size(illustrationSize),step=step)
                    val details=when(step) {
                        0 -> listOf(
                            Triple(Icons.Rounded.Insights,"Know your habits","See your daily app time."),
                            Triple(Icons.Rounded.SelfImprovement,"Make room for focus","Set limits that work for you."))
                        1 -> listOf(
                            Triple(if(usage) Icons.Rounded.CheckCircle else Icons.Rounded.Insights,
                                if(usage) "Usage access connected" else "App activity only",
                                if(usage) "Update access in Android Settings." else "See time spent in each app."),
                            Triple(Icons.Rounded.Lock,"Screen contents stay private","No messages or passwords are read."))
                        2 -> listOf(
                            Triple(if(blocking) Icons.Rounded.CheckCircle else Icons.Rounded.Apps,
                                if(blocking) "App blocking connected" else "Your chosen apps",
                                if(blocking) "Manage access in Android Settings." else "Set an allowance for each one."),
                            Triple(Icons.Rounded.Tune,"Easy to change","Adjust or pause your limits anytime."))
                        else -> listOf(
                            Triple(Icons.Rounded.PhoneAndroid,"Saved on your phone","Your history stays on this device."),
                            Triple(Icons.Rounded.ManageAccounts,"You're in control","Export or delete your data anytime."))
                    }
                    Column(Modifier.fillMaxWidth()) {
                        details.forEach { (icon,title,detail) ->
                            ListItem(
                                leadingContent={Icon(icon,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)},
                                headlineContent={Text(title,style=MaterialTheme.typography.titleSmall)},
                                supportingContent={Text(detail,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)},
                                colors=ListItemDefaults.colors(containerColor=Color.Transparent))
                        }
                    }
                }
            }
            }
        }
    }
    if(disclosure) AlertDialog(onDismissRequest={disclosure=false},title={Text("Optional app-blocking access")},
        text={Text("Unscroll uses Android Accessibility to detect app changes and show a restriction screen for apps you select. It does not read screen content, messages, passwords or screenshots. All data stays on this device. You can disable access in Android Settings at any time.")},
        confirmButton={TextButton(onClick={disclosure=false;context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}) { Text("Agree and open settings") }},
        dismissButton={TextButton(onClick={disclosure=false}) { Text("Not now") }})
}
