package com.unscroll.app.ui

import android.app.Application
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.data.*
import com.unscroll.app.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate

@dagger.hilt.android.lifecycle.HiltViewModel
class UnscrollViewModel @javax.inject.Inject constructor(application: Application) : AndroidViewModel(application) {
    private val app = application as UnscrollApplication
    private val _preferences=MutableStateFlow<Preferences?>(null)
    val preferences=_preferences.asStateFlow()
    private val preferenceWrites=kotlinx.coroutines.channels.Channel<Preferences>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private var pendingPreferences: Preferences?=null
    private val _requestedPage=MutableStateFlow<String?>(null)
    val requestedPage=_requestedPage.asStateFlow()
    val limits = app.database.dao().limits().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history = app.database.dao().focusHistory().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val clock = app.preferences.focus.stateIn(viewModelScope, SharingStarted.Eagerly, FocusClock(0,0,-1,false))
    private val _today = MutableStateFlow(UsageSnapshot())
    val today = _today.asStateFlow()
    private val _week = MutableStateFlow<List<Pair<LocalDate, UsageSnapshot>>>(emptyList())
    val week = _week.asStateFlow()
    private val _previousWeek=MutableStateFlow<List<Pair<LocalDate,UsageSnapshot>>>(emptyList())
    val previousWeek=_previousWeek.asStateFlow()
    private val _month=MutableStateFlow<List<Pair<LocalDate,UsageSnapshot>>>(emptyList())
    val month=_month.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    val installedLoading=MutableStateFlow(true)
    val installed = MutableStateFlow<List<AppUsage>>(emptyList())
    private var refreshJob: Job? = null
    private var lastRefresh=0L
    val boot: Int get() = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)
    init {
        viewModelScope.launch {
            app.preferences.values.collect { saved -> if(pendingPreferences==null) _preferences.value=saved }
        }
        viewModelScope.launch {
            for(value in preferenceWrites) {
                try {
                    app.preferences.update(value)
                    if(pendingPreferences==value) { pendingPreferences=null; _preferences.value=value }
                } catch(cancel: CancellationException) { throw cancel }
                catch(_: Exception) {
                    if(pendingPreferences==value) { pendingPreferences=null; _preferences.value=app.preferences.values.first() }
                    _error.value="Couldn’t save that setting. Please try again."
                }
            }
        }
        refresh()
        viewModelScope.launch(Dispatchers.IO) {
            try {
            val protected=com.unscroll.app.service.protectedPackages(app,includeOptional=false)
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            installed.value = app.packageManager.queryIntentActivities(intent, 0).map { info ->
                AppUsage(info.activityInfo.packageName, info.loadLabel(app.packageManager).toString(), 0, 0)
            }.distinctBy { it.packageName }.filter { it.packageName !in protected }.sortedBy { it.label.lowercase() }
            } catch(cancel: CancellationException) { throw cancel }
            catch(_: Exception) { _error.value="Couldn’t read installed apps. Reopen Unscroll to try again." }
            finally { installedLoading.value=false }
        }
    }
    fun openPage(page: String) { if(page in setOf("Today","Insights","Limits","Focus","Settings","Permission health","All apps","Habits")) _requestedPage.value=page }
    fun consumePage() { _requestedPage.value=null }
    fun resume() {
        if(SystemClock.elapsedRealtime()-lastRefresh>30_000L || _today.value.available!=app.usage.hasAccess()) refresh()
        mutate { app.focus.reconcile() }
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _busy.value = true; _error.value = null
            try {
                withContext(Dispatchers.IO) {
                val date = LocalDate.now()
                val snapshot = app.usage.read(date)
                _today.value = snapshot
                val days = (34 downTo 0).map { ago ->
                    val day = date.minusDays(ago.toLong())
                    var value = if (ago == 0) snapshot else app.usage.read(day)
                    if(ago>0 && !value.historyAvailable) {
                        val stored=app.database.dao().usage(day.toString(),day.toString()).first()
                        if(stored.isNotEmpty()) value=UsageSnapshot(apps=stored.map { AppUsage(it.packageName,it.label,it.durationMs,it.openings) },available=value.available,historyAvailable=true)
                    }
                    if (value.available) app.database.dao().replaceDay(day.toString(), value.apps.map { DailyUsageEntity(day.toString(), it.packageName, it.label, it.durationMs, it.openings) })
                    day to value
                }
                _week.value = days.takeLast(7)
                _previousWeek.value=days.dropLast(7).takeLast(7)
                val thisMonth=days.filter { it.first.year==date.year && it.first.month==date.month }.associateBy { it.first }
                _month.value=(1..date.lengthOfMonth()).map { number ->
                    val day=date.withDayOfMonth(number)
                    day to (thisMonth[day]?.second ?: UsageSnapshot())
                }
                app.limits.checkpoint()
                try { com.unscroll.app.widget.UnscrollWidgets.cacheUsage(app,snapshot,date) }
                catch(cancel: CancellationException) { throw cancel }
                catch(error: Exception) { android.util.Log.w("Unscroll","Widget refresh failed",error) }
                lastRefresh=SystemClock.elapsedRealtime()
                }
            } catch(cancel: CancellationException) { throw cancel }
            catch (_: SecurityException) { _today.value = UsageSnapshot(); _error.value = "Usage access changed. You can reconnect it in Settings." }
            catch (_: Exception) { _error.value = "Couldn’t read usage right now. Please try again." }
            finally { _busy.value = false }
        }
    }
    fun update(p: Preferences) {
        pendingPreferences=p
        _preferences.value=p
        preferenceWrites.trySend(p)
    }
    suspend fun persistLimit(limit: LimitEntity) {
        require(app.packageName !in limit.packages())
        app.limits.save(limit)
    }
    fun saveLimit(limit: LimitEntity)=mutate { persistLimit(limit) }
    fun deleteLimit(id: Long) = mutate { app.limits.delete(id) }
    suspend fun appHours(packageName: String)=app.usage.read(LocalDate.now(),packageName)
    fun startFocus(minutes: Int) = mutate { app.focus.start(minutes) }
    fun toggleFocus() = mutate { app.focus.toggle() }
    fun finishFocus(completed: Boolean) = mutate { if(completed) app.focus.reconcile() else app.focus.end() }
    private fun mutate(action: suspend () -> Unit) {
        viewModelScope.launch {
            try { action() }
            catch(cancel: CancellationException) { throw cancel }
            catch(_: Exception) { _error.value="Couldn’t save that change. Please try again." }
        }
    }
}
