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
    val preferences = app.preferences.values.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val limits = app.database.dao().limits().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history = app.database.dao().focusHistory().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val clock = app.preferences.focus.stateIn(viewModelScope, SharingStarted.Eagerly, FocusClock(0,0,-1,false))
    private val _today = MutableStateFlow(UsageSnapshot())
    val today = _today.asStateFlow()
    private val _week = MutableStateFlow<List<Pair<LocalDate, UsageSnapshot>>>(emptyList())
    val week = _week.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    val installed = MutableStateFlow<List<AppUsage>>(emptyList())
    private var refreshJob: Job? = null
    private var focusMutation: Job? = null
    val boot: Int get() = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)
    init {
        refresh()
        viewModelScope.launch(Dispatchers.IO) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            installed.value = app.packageManager.queryIntentActivities(intent, 0).map { info ->
                AppUsage(info.activityInfo.packageName, info.loadLabel(app.packageManager).toString(), 0, 0)
            }.distinctBy { it.packageName }.filter { it.packageName != app.packageName }.sortedBy { it.label.lowercase() }
        }
        viewModelScope.launch {
            app.preferences.focus.collect { c ->
                if (c.running && c.bootId != boot) app.preferences.saveFocus(c.copy(running = false))
            }
        }
    }
    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _busy.value = true; _error.value = null
            try {
                val date = LocalDate.now()
                val snapshot = app.usage.read(date)
                _today.value = snapshot
                val days = (6 downTo 0).map { ago ->
                    val day = date.minusDays(ago.toLong())
                    val value = if (ago == 0) snapshot else app.usage.read(day)
                    if (value.available) app.database.dao().replaceDay(day.toString(), value.apps.map { DailyUsageEntity(day.toString(), it.packageName, it.label, it.durationMs, it.openings) })
                    day to value
                }
                _week.value = days
            } catch (_: SecurityException) { _today.value = UsageSnapshot(); _error.value = "Usage access changed. You can reconnect it in Settings." }
            catch (_: Exception) { _error.value = "Couldn’t read usage right now. Please try again." }
            finally { _busy.value = false }
        }
    }
    fun update(p: Preferences) { viewModelScope.launch { app.preferences.update(p) } }
    fun saveLimit(limit: LimitEntity) { viewModelScope.launch { app.database.dao().saveLimit(limit) } }
    fun deleteLimit(id: Long) { viewModelScope.launch { app.database.dao().deleteLimit(id) } }
    fun startFocus(minutes: Int) = mutateFocus { app.preferences.saveFocus(FocusClock(minutes * 60_000L, SystemClock.elapsedRealtime(), boot, true)) }
    fun toggleFocus() = mutateFocus {
        val current = app.preferences.focus.first()
        app.preferences.saveFocus(current.copy(remainingMs = current.remaining(SystemClock.elapsedRealtime(), boot), anchorElapsedMs = SystemClock.elapsedRealtime(), bootId = boot, running = !current.running))
    }
    fun finishFocus(completed: Boolean) = mutateFocus {
        val current = app.preferences.focus.first()
        if (current.remainingMs == 0L && !current.running) return@mutateFocus
        // Duration is recorded only for completed sessions; partial accounting is a later feature.
        if (completed) app.database.dao().saveFocus(FocusEntity(endedAt = System.currentTimeMillis(), durationMs = current.totalMs, label = "Focus", completed = true))
        app.preferences.saveFocus(FocusClock(0,0,boot,false))
    }
    private fun mutateFocus(action: suspend () -> Unit) {
        if (focusMutation?.isActive == true) return
        focusMutation = viewModelScope.launch { action() }
    }
}
