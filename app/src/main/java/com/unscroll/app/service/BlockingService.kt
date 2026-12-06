package com.unscroll.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.domain.*
import com.unscroll.app.data.Preferences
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
import kotlinx.coroutines.flow.collectLatest
import java.time.ZonedDateTime

/** Observes package transitions only. No node traversal or content retrieval. */
class BlockingService : AccessibilityService() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val app get()=application as UnscrollApplication
    private var rules=emptyList<Rule>()
    private var activePackage: String?=null
    private var check: Job?=null
    private var overlay: ComposeView?=null
    private var overlayOwner: OverlayOwner?=null
    private val windows get()=getSystemService(WindowManager::class.java)
    private val safePackages by lazy {
        val home=packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0)?.activityInfo?.packageName
        val dial=packageManager.resolveActivity(Intent(Intent.ACTION_DIAL),0)?.activityInfo?.packageName
        val settings=listOf(android.provider.Settings.ACTION_SETTINGS,android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS,android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).mapNotNull { action -> packageManager.resolveActivity(Intent(action),0)?.activityInfo?.packageName }
        val keyboards=(getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).inputMethodList.map { it.packageName }
        setOfNotNull(packageName,"com.android.settings","com.android.systemui",home,dial,"com.android.phone","com.android.emergency")+keyboards+settings
    }
    override fun onServiceConnected() {
        scope.launch {
            app.database.dao().limits().collectLatest { limits ->
                rules=limits.map { Rule(it.id,setOf(it.packageName),RuleType.DAILY_TIME,it.minutes*60_000L,it.enabled) }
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
        activePackage=pkg
        removeOverlay()
        evaluate(pkg)
    }
    private fun evaluate(pkg: String) {
        check?.cancel()
        check=scope.launch {
            if(pkg in safePackages || rules.none { it.enabled && pkg in it.packages } || !app.usage.hasAccess()) { removeOverlay(); return@launch }
            try {
                val snapshot=app.usage.read(java.time.LocalDate.now())
                if(activePackage!=pkg) return@launch
                val decision=RuleEngine.evaluate(rules,RuleContext(pkg,ZonedDateTime.now(),snapshot.apps.associate { it.packageName to it.durationMs },safePackages=safePackages))
                if(decision!=null) {
                    showOverlay(pkg,decision.reason)
                    val midnight=java.time.LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()-System.currentTimeMillis()
                    delay(midnight.coerceAtLeast(1000))
                    if(activePackage==pkg) evaluate(pkg)
                } else {
                    removeOverlay()
                    val used=snapshot.apps.firstOrNull { it.packageName==pkg }?.durationMs ?: 0L
                    val wait=rules.filter { it.enabled && pkg in it.packages }.minOfOrNull { it.threshold-used } ?: return@launch
                    val midnight=java.time.LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()-System.currentTimeMillis()
                    // One wake-up at the next boundary, rather than continuous foreground polling.
                    delay(minOf(wait,midnight).coerceAtLeast(1000))
                    if(activePackage==pkg) evaluate(pkg)
                }
            } catch(cancel: CancellationException) { throw cancel }
            catch (_: Exception) { removeOverlay() }
        }
    }
    private fun showOverlay(pkg: String,reason: String) {
        if(overlay!=null) return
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
                        limits={ removeOverlay(); activePackage=null; startActivity(Intent(this@BlockingService,com.unscroll.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(com.unscroll.app.MainActivity.EXTRA_DESTINATION,"Limits")) })
                }
            }
        }
        val params=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT)
        runCatching { windows.addView(layout,params); overlay=layout; overlayOwner=owner }
            .onFailure { layout.disposeComposition(); owner.destroy() }
    }
    private fun removeOverlay() {
        overlay?.let { it.disposeComposition(); runCatching { windows.removeView(it) } }
        overlayOwner?.destroy()
        overlay=null; overlayOwner=null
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
    override fun onInterrupt() { check?.cancel(); removeOverlay() }
    override fun onDestroy() { scope.cancel(); removeOverlay(); super.onDestroy() }
}
