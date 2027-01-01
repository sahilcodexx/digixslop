package com.unscroll.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.SystemClock
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.data.*
import com.unscroll.app.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.ZonedDateTime

/** Optional Android package suspension, sharing the existing rule evaluator and recovery journal. */
class LauncherRestrictions(private val app: UnscrollApplication) {
    private val policy=app.getSystemService(DevicePolicyManager::class.java)
    private val admin=ComponentName(app,RestrictionAdminReceiver::class.java)
    // Device-local consent and recovery journal must never be imported from a usage backup.
    private val storage=app.getSharedPreferences("launcher_restrictions",Context.MODE_PRIVATE)
    private val requests=Channel<Unit>(Channel.CONFLATED)
    private val mutex=Mutex()
    data class Status(val enabled: Boolean=false,val available: Boolean=false,val message: String="Checking launcher suspension access…")
    private val mutableStatus=MutableStateFlow(Status())
    val status: StateFlow<Status> = mutableStatus.asStateFlow()
    val shizuku=ShizukuSuspension(app) { refresh() }

    private fun owner()=policy.isDeviceOwnerApp(app.packageName) || policy.isProfileOwnerApp(app.packageName)
    private fun managedAvailable()=runCatching {
        owner() || DevicePolicyManager.DELEGATION_PACKAGE_ACCESS in policy.getDelegatedScopes(null,app.packageName)
    }.getOrDefault(false)
    private fun preferredBackend(): String? = if(managedAvailable()) "managed" else shizuku.authorizedUid()?.let { "shizuku:$it" }
    private fun backend()=storage.getString("backend","managed")!!
    private fun available()=if(storage.getBoolean("enabled",false) || owned().isNotEmpty()) {
        if(backend()=="managed") managedAvailable() else backend()==shizuku.authorizedUid()?.let { "shizuku:$it" }
    } else preferredBackend()!=null
    private fun owned(): Set<String> = storage.getStringSet("owned",emptySet())!!.toSet()
    private fun saveOwned(packages: Set<String>) {
        check(storage.edit().putStringSet("owned",packages).commit()) { "Could not save suspension recovery journal" }
    }
    private fun suspended(pkg: String)=try {
        app.packageManager.getApplicationInfo(pkg,0).flags and ApplicationInfo.FLAG_SUSPENDED != 0
    }
        catch(_: PackageManager.NameNotFoundException) { false }

    private val reconciler=SuspensionReconciler({ owned() },{ saveOwned(it) },{ suspended(it) }) { pkg,value ->
        if(backend()=="managed") policy.setPackagesSuspended(if(owner()) admin else null,arrayOf(pkg),value).isEmpty()
        else {
            check(backend()==shizuku.authorizedUid()?.let { "shizuku:$it" }) { "Restore the Shizuku mode that owns these suspensions" }
            shizuku.setSuspended(pkg,value)
        }
    }

    fun refresh() { requests.trySend(Unit) }

    suspend fun setEnabled(enabled: Boolean) = mutex.withLock {
        if(enabled && !available()) {
            refresh()
            return@withLock
        }
        val edit=storage.edit().putBoolean("enabled",enabled)
        // Keep the journal tied to its suspender identity until every owned suspension is released.
        if(enabled && owned().isEmpty() && !storage.getBoolean("enabled",false)) edit.putString("backend",checkNotNull(preferredBackend()))
        check(edit.commit())
        refresh()
    }

    fun start() {
        shizuku.start()
        // Android sends delegation changes only to runtime-registered receivers.
        val receiver=object : BroadcastReceiver() {
            override fun onReceive(context: Context,intent: Intent) {
                if(intent.action==DevicePolicyManager.ACTION_APPLICATION_DELEGATION_SCOPES_CHANGED) refresh()
            }
        }
        val filter=IntentFilter(DevicePolicyManager.ACTION_APPLICATION_DELEGATION_SCOPES_CHANGED)
        if(Build.VERSION.SDK_INT>=33) app.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED)
        else app.registerReceiver(receiver,filter)
        app.scope.launch { app.habits.events.collect { refresh() } }
        app.scope.launch {
            combine(app.database.dao().limits().map { rows -> rows.map {
                it.copy(checkpointAt=0,usedMs=if(it.usedMs>=it.minutes*60_000L) it.minutes*60_000L else 0)
            } }.distinctUntilChanged(),app.preferences.focus,app.preferences.values.map { it.focusApps }.distinctUntilChanged()) { _,_,_ -> Unit }
                .collect { refresh() }
        }
        app.scope.launch {
            while(isActive) {
                val wait=synchronize()
                if(wait==null) requests.receive() else withTimeoutOrNull(wait.coerceAtLeast(1_000)) { requests.receive() }
            }
        }
    }

    internal suspend fun synchronize(): Long? = mutex.withLock {
        val wait=try { reconcile() }
        catch(cancel: CancellationException) { throw cancel }
        catch(error: Exception) {
            android.util.Log.e("Unscroll","Launcher suspension sync failed",error)
            mutableStatus.value=Status(storage.getBoolean("enabled",false),runCatching { available() }.getOrDefault(false),
                "Launcher sync failed. Any pending release will be retried. Existing app blocking remains available.")
            60_000L
        }
        // Keep an independent wake-up: a suspended app cannot generate foreground events.
        schedule(wait)
        wait
    }

    private suspend fun reconcile(): Long? {
        val enabled=storage.getBoolean("enabled",false)
        val available=available()
        if(!available) {
            mutableStatus.value=Status(enabled,false,if(owned().isEmpty())
                "Connect and authorize Shizuku, or use device/profile management access, to suspend apps in the launcher."
                else "Suspension access was lost. Restore the same Shizuku mode or management access to release pending apps. Existing blocking remains available.")
            return if(owned().isEmpty()) null else 60_000L
        }
        if(backend().startsWith("shizuku:") && (enabled || owned().isNotEmpty())) shizuku.connect()
        if(!enabled) {
            val result=reconciler.reconcile(emptySet())
            mutableStatus.value=Status(false,true,if(result.failed.isEmpty()) "Suspension access is available. Launcher suspension is off."
                else "Releasing ${result.failed.size} app(s). Android refused the change; retrying.")
            return if(result.failed.isEmpty()) null else 60_000L
        }
        val limits=app.limits.checkpoint().filter { it.enabled }
        val preferences=app.preferences.values.first()
        val clock=app.preferences.focus.first()
        val focusActive=clock.running && clock.bootId==app.boot && clock.remaining(SystemClock.elapsedRealtime(),app.boot)>0
        val now=ZonedDateTime.now()
        val usage=if(limits.any { it.mode=="DAILY" || it.mode=="OPENINGS" }) app.usage.read(now.toLocalDate()) else UsageSnapshot()
        val habits=app.habits.settings.value
        val scheduledFocus=focusScheduleRule(preferences)
        val candidates=(if(habits.bedtime) habits.apps else emptySet()) + limits.flatMap { it.packages() }.toSet() + (if(focusActive) preferences.focusApps else emptySet()) + (scheduledFocus?.packages ?: emptySet())
        val safe=protectedPackages(app)
        val desired=candidates.filterTo(mutableSetOf()) { pkg ->
            pkg !in safe && app.habits.breakUntil(pkg)==null && ((pkg in habits.apps && habits.asleep(now)) || restrictedApp(pkg,limits,usage,now) || (focusActive && pkg in preferences.focusApps) || (scheduledFocus!=null && pkg in scheduledFocus.packages && scheduledFocus.schedule?.contains(now)==true))
        }
        val result=reconciler.reconcile(desired)
        mutableStatus.value=Status(true,true,when {
            result.failed.isNotEmpty() -> "Android refused ${result.failed.size} suspension change(s). Existing blocking remains available; retrying."
            result.external.isNotEmpty() -> "${owned().size} app(s) suspended by digixslop; ${result.external.size} already suspended elsewhere. Your launcher controls their appearance."
            else -> "${owned().size} app(s) suspended by digixslop. Your launcher controls dimming or badges; Android shows its own restriction dialog."
        })
        var wait=Duration.between(now,now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toMillis()
        candidates.mapNotNull { app.habits.breakUntil(it) }.forEach { wait=minOf(wait,it-SystemClock.elapsedRealtime()) }
        if(habits.bedtime) {
            wait=minOf(wait,nextBedtimeBoundary(now,habits.start,habits.end))
        }
        limits.filter { it.mode=="SCHEDULE" }.forEach { wait=minOf(wait,it.schedule().nextBoundary(now)) }
        scheduledFocus?.schedule?.let { wait=minOf(wait,it.nextBoundary(now)) }
        if(focusActive) wait=minOf(wait,clock.remaining(SystemClock.elapsedRealtime(),app.boot))
        if(result.failed.isNotEmpty() || limits.any { it.mode=="DAILY" || it.mode=="PERSISTENT" && it.usedMs<it.minutes*60_000L }) wait=minOf(wait,60_000L)
        return wait
    }

    private fun schedule(wait: Long?) {
        val manager=app.getSystemService(AlarmManager::class.java)
        val pending=PendingIntent.getBroadcast(app,482,Intent(app,LauncherRestrictionReceiver::class.java).setAction(LauncherRestrictionReceiver.ACTION_SYNC),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if(wait==null) manager.cancel(pending)
        else manager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,SystemClock.elapsedRealtime()+wait.coerceAtLeast(1_000),pending)
    }
}

/** Only used if this app has separately been provisioned as a device/profile owner. */
class RestrictionAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context,intent: Intent) { (context.applicationContext as UnscrollApplication).launcherRestrictions.refresh() }
    override fun onDisabled(context: Context,intent: Intent) { (context.applicationContext as UnscrollApplication).launcherRestrictions.refresh() }
}

class LauncherRestrictionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action !in setOf(ACTION_SYNC,Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED)) return
        val pending=goAsync()
        val app=context.applicationContext as UnscrollApplication
        app.scope.launch {
            try { withTimeout(8_000) { app.launcherRestrictions.synchronize() } }
            finally { pending.finish() }
        }
    }
    companion object { const val ACTION_SYNC="com.unscroll.app.action.SYNC_LAUNCHER_RESTRICTIONS" }
}
