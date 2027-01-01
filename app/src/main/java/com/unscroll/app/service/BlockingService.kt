package com.unscroll.app.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.content.Context
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.Build
import android.provider.Settings
import android.graphics.PixelFormat
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.domain.*
import com.unscroll.app.data.*
import com.unscroll.app.ui.BlockedScreen
import com.unscroll.app.ui.UnscrollTheme
import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.ZonedDateTime

/** Observes package transitions only. No node traversal or content retrieval. */
class BlockingService : AccessibilityService() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val app get()=application as UnscrollApplication
    private var activePackage: String?=null
    private var check: Job?=null
    private var overlay: ComposeView?=null
    private var overlayReason: String?=null
    private var overlayOwner: OverlayOwner?=null
    private val windows get()=getSystemService(WindowManager::class.java)
    private val safePackages get() = protectedPackages(this)
    private var watchingClock=false
    private val clockChanges=object : BroadcastReceiver() {
        override fun onReceive(context: Context,intent: Intent) { app.launcherRestrictions.refresh(); activePackage?.let { evaluate(it) } }
    }
    override fun onServiceConnected() {
        app.launcherRestrictions.refresh()
        if(!watchingClock) {
            val filter=IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED); addAction(Intent.ACTION_SCREEN_ON)
            }
            if(Build.VERSION.SDK_INT>=33) registerReceiver(clockChanges,filter,Context.RECEIVER_NOT_EXPORTED) else registerReceiver(clockChanges,filter)
            watchingClock=true
        }
        scope.launch { app.habits.events.collectLatest { activePackage?.let { evaluate(it) } } }
        scope.launch {
            combine(app.database.dao().limits().map { rows -> rows.map { it.copy(usedMs=0,checkpointAt=0) } }.distinctUntilChanged(),
                app.preferences.focus,app.preferences.values) { _,_,_ -> Unit }.collectLatest {
                activePackage?.let { evaluate(it) }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if(event?.eventType!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg=event.packageName?.toString() ?: return
        // Ignore our own overlay's window event; other apps and Settings always dismiss it.
        if(pkg==packageName && overlay!=null) return
        if(pkg==activePackage) return
        app.habits.leave(activePackage)
        activePackage=pkg
        app.launcherRestrictions.refresh()
        removeOverlay()
        evaluate(pkg)
    }
    private fun evaluate(pkg: String) {
        check?.cancel()
        check=scope.launch {
            try {
                if(pkg in safePackages) { app.limits.setBlockedPackage(null); removeOverlay(); return@launch }
                val breakUntil=app.habits.breakUntil(pkg)
                if(breakUntil!=null) {
                    app.limits.setBlockedPackage(null); removeOverlay()
                    delay((breakUntil-android.os.SystemClock.elapsedRealtime()).coerceAtLeast(1))
                    if(activePackage==pkg) evaluate(pkg)
                    return@launch
                }
                val habits=app.habits.settings.value
                val habitApp=pkg in habits.apps
                val bedtime=habitApp && habits.asleep(ZonedDateTime.now())
                val limits=app.limits.checkpoint().filter { it.enabled && pkg in it.packages() }
                app.launcherRestrictions.refresh()
                val preferences=app.preferences.values.first()
                val clock=app.preferences.focus.first()
                val focusActive=clock.running && clock.bootId==app.boot && clock.remaining(android.os.SystemClock.elapsedRealtime(),app.boot)>0
                val focusBlocked=focusActive && pkg in preferences.focusApps
                val scheduledFocus=focusScheduleRule(preferences)?.takeIf { pkg in it.packages }
                if(limits.isEmpty() && !focusBlocked && scheduledFocus==null && !habitApp) { app.limits.setBlockedPackage(null); removeOverlay(); return@launch }
                val snapshot=if(limits.any { it.mode=="DAILY" || it.mode=="OPENINGS" }) app.usage.read(java.time.LocalDate.now()) else UsageSnapshot()
                if(activePackage!=pkg) return@launch
                val now=ZonedDateTime.now()
                val usage=snapshot.apps.associate { it.packageName to it.durationMs }
                val launches=snapshot.apps.associate { it.packageName to it.openings }
                val rules=limits.filter { (it.mode!="DAILY" && it.mode!="OPENINGS") || snapshot.available }.map { it.toRule() }+
                    (if(focusBlocked) listOf(Rule(Long.MIN_VALUE,preferences.focusApps,RuleType.FOCUS)) else emptyList())+
                    listOfNotNull(scheduledFocus)
                val decision=RuleEngine.evaluate(rules,RuleContext(pkg,now,usage,launches=launches,focusActive=focusActive,
                    safePackages=safePackages,persistentMs=limits.associate { it.id to it.usedMs }))
                app.limits.setBlockedPackage(if(decision!=null || bedtime) pkg else null)
                if(decision!=null || bedtime) showOverlay(pkg,if(bedtime) "Your bedtime routine is active." else decision!!.reason,if(decision?.ruleId==Long.MIN_VALUE || decision?.ruleId==Long.MIN_VALUE+1) "Focus" else "Limits")
                else if(habitApp && habits.pause && !app.habits.allowedVisit(pkg)) showOverlay(pkg,"Take a breath. What are you opening this app for?","Limits",intention=true)
                else removeOverlay()
                // Run as a child of `check` so rapid app switching cancels stale usage queries.
                if(habitApp && habits.reminders) launch {
                    try {
                        val end=System.currentTimeMillis()
                        val recent=app.usage.readInterval(end-3_600_000,end).apps.firstOrNull { it.packageName==pkg }
                        if(activePackage==pkg && recent!=null && recent.openings>=8) Reminders.openings(app,pkg,recent.label,recent.openings)
                    } catch(cancel: CancellationException) { throw cancel }
                    catch(error: Exception) { android.util.Log.w("Unscroll","Habit reminder unavailable",error) }
                }
                val midnight=java.time.Duration.between(now,now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toMillis()
                var wait=midnight
                if(habitApp && habits.bedtime) {
                    wait=minOf(wait,nextBedtimeBoundary(now,habits.start,habits.end))
                }
                if(focusBlocked) wait=minOf(wait,clock.remaining(android.os.SystemClock.elapsedRealtime(),app.boot))
                scheduledFocus?.schedule?.let { wait=minOf(wait,it.nextBoundary(now)) }
                limits.forEach { rule ->
                    if(rule.mode=="SCHEDULE") wait=minOf(wait,rule.schedule().nextBoundary(now))
                    else if(rule.mode=="PERSISTENT" || snapshot.available) {
                        val used=if(rule.mode=="PERSISTENT") rule.usedMs else rule.packages().sumOf { usage[it] ?: 0 }
                        val remaining=rule.minutes*60_000L-used
                        if(remaining>0) {
                            wait=minOf(wait,remaining)
                            if(rule.mode=="PERSISTENT") wait=minOf(wait,60_000L)
                            if(preferences.limitReminders) {
                                val lead=reminderLead(rule.minutes*60_000L)
                                if(remaining<=lead) Reminders.budget(app,rule,remaining)
                                else wait=minOf(wait,remaining-lead)
                            }
                        }
                    }
                }
                delay(wait.coerceAtLeast(1000))
                if(activePackage==pkg) evaluate(pkg)
            } catch(cancel: CancellationException) { throw cancel }
            catch (error: Exception) { android.util.Log.e("Unscroll","Restriction evaluation failed",error); removeOverlay() }
        }
    }
    private fun showOverlay(pkg: String,reason: String,destination: String,intention: Boolean=false) {
        if(overlay!=null && overlayReason==reason) return
        removeOverlay()
        val label=runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg,0)).toString() }.getOrDefault("This app")
        val owner=OverlayOwner()
        val layout=ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val preferences by app.preferences.values.collectAsState(Preferences())
                UnscrollTheme(preferences) {
                    BlockedScreen(label,reason,
                        home={ performGlobalAction(GLOBAL_ACTION_HOME); removeOverlay(); activePackage=null },
                        limits={ removeOverlay(); activePackage=null; startActivity(Intent(this@BlockingService,com.unscroll.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(com.unscroll.app.MainActivity.EXTRA_DESTINATION,destination)) },
                        manageLabel=if(destination=="Focus") "Manage focus" else "Manage limits",packageName=pkg,
                        intention=intention,
                        proceed={ app.habits.allowVisit(pkg); removeOverlay() },
                        allowBreak=!intention && app.habits.canBreak(pkg),
                        takeBreak={ minutes -> if(app.habits.takeBreak(pkg,minutes)) { removeOverlay(); evaluate(pkg) } })
                }
            }
        }
        val params=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT)
        runCatching { windows.addView(layout,params); overlay=layout; overlayOwner=owner; overlayReason=reason }
            .onFailure { android.util.Log.e("Unscroll","Restriction window failed",it); layout.disposeComposition(); owner.destroy() }
    }
    private fun removeOverlay() {
        overlay?.let { it.disposeComposition(); runCatching { windows.removeView(it) } }
        overlayOwner?.destroy()
        overlay=null; overlayOwner=null; overlayReason=null
    }
    internal class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
        override val lifecycle=LifecycleRegistry(this)
        private val controller=SavedStateRegistryController.create(this)
        override val savedStateRegistry get()=controller.savedStateRegistry
        init {
            controller.performAttach()
            controller.performRestore(null)
            lifecycle.currentState=Lifecycle.State.RESUMED
        }
        fun destroy() { lifecycle.currentState=Lifecycle.State.DESTROYED }
    }
    override fun onInterrupt() { check?.cancel(); removeOverlay(); app.scope.launch { app.limits.setBlockedPackage(null) } }
    override fun onDestroy() { if(watchingClock) unregisterReceiver(clockChanges); scope.cancel(); removeOverlay(); app.scope.launch { app.limits.setBlockedPackage(null) }; super.onDestroy() }
}

fun isBlockingServiceEnabled(context: Context): Boolean {
    val enabled=Settings.Secure.getString(context.contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    val target=ComponentName(context,BlockingService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it)==target }
}

fun protectedPackages(context: Context,includeOptional: Boolean=true): Set<String> = with(context) {
        val home=packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0)?.activityInfo?.packageName
        val dial=packageManager.resolveActivity(Intent(Intent.ACTION_DIAL),0)?.activityInfo?.packageName
        val settings=listOf(android.provider.Settings.ACTION_SETTINGS,android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS,android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).mapNotNull { action -> packageManager.resolveActivity(Intent(action),0)?.activityInfo?.packageName }
        val keyboards=(getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).enabledInputMethodList.map { it.packageName }
        val habits=(applicationContext as UnscrollApplication).habits.settings.value
        val paymentApps=if(includeOptional && habits.safePayments) setOf("com.google.android.apps.nbu.paisa.user","com.google.android.apps.walletnfcrel","com.phonepe.app","net.one97.paytm","com.paypal.android.p2pmobile","in.org.npci.upiapp") else emptySet()
        setOfNotNull(packageName,"com.android.settings","com.android.systemui",home,dial,"com.android.phone","com.android.emergency")+keyboards+settings+paymentApps+(if(includeOptional) habits.excluded else emptySet())
    }
