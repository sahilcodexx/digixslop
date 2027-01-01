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
    private val _daySnapshots=MutableStateFlow<Map<LocalDate,UsageSnapshot>>(emptyMap())
    val daySnapshots=_daySnapshots.asStateFlow()
    private val _safePackages=MutableStateFlow<Set<String>>(emptySet())
    val safePackages=_safePackages.asStateFlow()
    private val _oldestSavedDay=MutableStateFlow<LocalDate?>(null)
    val oldestSavedDay=_oldestSavedDay.asStateFlow()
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
        viewModelScope.launch(Dispatchers.IO) {
            app.habits.events.collect { refreshSafePackages() }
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
            catch(_: Exception) { _error.value="Couldn’t read installed apps. Reopen digixslop to try again." }
            finally { installedLoading.value=false }
        }
    }
    fun openPage(page: String) { if(page in setOf("Today","Insights","Limits","Focus","Settings","Permission health","All apps","Habits")) _requestedPage.value=page }
    fun consumePage() { _requestedPage.value=null }
    private fun refreshSafePackages() {
        runCatching { com.unscroll.app.service.protectedPackages(app) }.onSuccess { _safePackages.value=it }
    }
    fun resume() {
        viewModelScope.launch(Dispatchers.IO) { refreshSafePackages() }
        if(SystemClock.elapsedRealtime()-lastRefresh>30_000L || _today.value.available!=app.usage.hasAccess()) refresh()
        mutate { app.focus.reconcile() }
    }

    private suspend fun readStoredRange(from: LocalDate, to: LocalDate): Map<LocalDate, UsageSnapshot> {
        val rows=app.database.dao().usage(from.toString(),to.toString()).first().groupBy { LocalDate.parse(it.date) }
        val hourlyRows=app.database.dao().hourlyRange(from.toString(),to.toString()).associateBy { LocalDate.parse(it.date) }
        val keys=(rows.keys+hourlyRows.keys)
        return keys.associateWith { day ->
            val list=rows[day].orEmpty()
            val h=hourlyRows[day]
            UsageSnapshot(
                apps=list.map { AppUsage(it.packageName,it.label,it.durationMs,it.openings,app.usage.categoryOf(it.packageName)) },
                hourly=if(h!=null) decodeHourly(h.hourly) else List(24) { 0L },
                unlocks=h?.unlocks ?: 0,
                available=true,historyAvailable=true
            )
        }
    }

    fun refresh() = refresh(false)

    fun refresh(forceHistory: Boolean) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _busy.value = true; _error.value = null
            try {
                withContext(Dispatchers.IO) {
                refreshSafePackages()
                val date = LocalDate.now()
                val snapshot = app.usage.read(date)
                _today.value = snapshot
                val currentSunday = weekStart(date)
                val from = minOf(currentSunday.minusDays(7), date.minusDays(13))
                val storedByDay = readStoredRange(from, date)
                val merged = _daySnapshots.value.toMutableMap()
                val span = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(date) }.toList()
                val days = span.map { day ->
                    val stored = storedByDay[day]
                    val shouldQuery = day == date || day == date.minusDays(1) || stored == null ||
                        (forceHistory && day >= date.minusDays(6))
                    var value = when {
                        day == date -> snapshot
                        shouldQuery -> app.usage.read(day)
                        else -> stored.copy(available = snapshot.available)
                    }
                    val storedTotal = stored?.totalMs ?: 0L
                    if (day < date && stored != null && !shouldReplaceStoredDay(day, date, value, storedTotal)) {
                        value = stored.copy(available = snapshot.available)
                    } else if (shouldReplaceStoredDay(day, date, value, storedTotal)) {
                        val entities = value.apps.map { DailyUsageEntity(day.toString(), it.packageName, it.label, it.durationMs, it.openings) }
                        if (day == date || value.totalMs != storedTotal || stored == null) {
                            app.database.dao().replaceDay(day.toString(), entities)
                            if (value.hourly.any { it > 0L } || value.unlocks > 0) {
                                app.database.dao().upsertHourly(DailyHourlyEntity(day.toString(), encodeHourly(value.hourly), value.unlocks))
                            }
                        } else if (stored.hourly.none { it > 0L } && value.hourly.any { it > 0L }) {
                            app.database.dao().upsertHourly(DailyHourlyEntity(day.toString(), encodeHourly(value.hourly), value.unlocks))
                        }
                    }
                    merged[day] = value
                    day to value
                }
                val prefs = app.preferences.values.first()
                if (prefs.retentionDays > 0) {
                    val cutoff = date.minusDays(prefs.retentionDays.toLong())
                    app.database.dao().deleteBefore(cutoff.toString())
                    app.database.dao().deleteHourlyBefore(cutoff.toString())
                    merged.keys.removeAll { it.isBefore(cutoff) }
                }
                _daySnapshots.value = merged
                _week.value = days.takeLast(7)
                _previousWeek.value = days.dropLast(7).takeLast(7)
                _oldestSavedDay.value = app.database.dao().allUsage().firstOrNull()?.let { runCatching { LocalDate.parse(it.date) }.getOrNull() }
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

    fun loadWeek(sunday: LocalDate) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val today = LocalDate.now()
                val start = sunday.minusDays(7)
                val end = minOf(sunday.plusDays(6), today)
                if (end.isBefore(start)) return@launch
                val stored = readStoredRange(start, end)
                val hasAccess = app.usage.hasAccess()
                val merged = _daySnapshots.value.toMutableMap()
                generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.forEach { day ->
                    if (merged[day]?.historyAvailable == true) return@forEach
                    val fromDb = stored[day]
                    val value = when {
                        fromDb != null -> fromDb.copy(available = hasAccess)
                        hasAccess -> app.usage.read(day).also { incoming ->
                            if (shouldReplaceStoredDay(day, today, incoming, 0L)) {
                                app.database.dao().replaceDay(day.toString(), incoming.apps.map { DailyUsageEntity(day.toString(), it.packageName, it.label, it.durationMs, it.openings) })
                                if (incoming.hourly.any { it > 0L } || incoming.unlocks > 0) {
                                    app.database.dao().upsertHourly(DailyHourlyEntity(day.toString(), encodeHourly(incoming.hourly), incoming.unlocks))
                                }
                            }
                        }
                        else -> UsageSnapshot()
                    }
                    merged[day] = value
                }
                _daySnapshots.value = merged
            } catch(cancel: CancellationException) { throw cancel }
            catch(_: Exception) { /* keep previously loaded snapshots visible */ }
        }
    }

    fun applyRetention(days: Int) {
        val current = _preferences.value ?: return
        update(current.copy(retentionDays = days))
        mutate {
            DataManager(app).applyRetention(days)
            if (days > 0) {
                val cutoff = LocalDate.now().minusDays(days.toLong())
                _daySnapshots.value = _daySnapshots.value.filterKeys { !it.isBefore(cutoff) }
            }
        }
    }
    fun setCategoryOverride(packageName: String, category: String) {
        val current = _preferences.value ?: return
        val next = current.categoryOverrides.toMutableMap()
        if (category == app.usage.categoryOf(packageName)) next.remove(packageName) else next[packageName] = category
        update(current.copy(categoryOverrides = next))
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
