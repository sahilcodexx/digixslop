package com.unscroll.app

import android.app.Application
import androidx.room.Room
import com.unscroll.app.data.*
import android.os.SystemClock
import android.provider.Settings
import com.unscroll.app.service.FocusAlarmReceiver
import com.unscroll.app.widget.UnscrollWidgets
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@dagger.hilt.android.HiltAndroidApp
class UnscrollApplication : Application() {
    val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO+CoroutineExceptionHandler { _,error ->
        android.util.Log.e("Unscroll","Background update failed",error)
    })
    val database by lazy { Room.databaseBuilder(this, UnscrollDatabase::class.java, "unscroll.db").addMigrations(RULE_MIGRATION,HOURLY_MIGRATION).build() }
    val preferences by lazy { PreferenceStore(this) }
    val habits by lazy { HabitStore(this,{ boot }) }
    val usage by lazy { UsageDataSource(this) }
    val limits by lazy { LimitStore(database.dao(),{ from,to -> usage.readInterval(from,to) }) }
    val launcherRestrictions by lazy { com.unscroll.app.service.LauncherRestrictions(this) }
    val boot: Int get()=Settings.Global.getInt(contentResolver,Settings.Global.BOOT_COUNT,0)
    val focus by lazy { FocusController(preferences,database.dao(),SystemClock::elapsedRealtime,{boot},System::currentTimeMillis,{ com.unscroll.app.service.Reminders.focus(this) }) }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        scope.launch { UnscrollWidgets.updateAll(this@UnscrollApplication,refreshUsage=false) }
    }

    override fun onCreate() {
        super.onCreate()
        launcherRestrictions.start()
        scope.launch { habits.events.collectLatest {
            habits.nextBreakExpiry()?.let { deadline ->
                delay((deadline-SystemClock.elapsedRealtime()).coerceAtLeast(1))
                habits.notifyExpiry()
            }
        } }
        scope.launch { habits.settings.collect { com.unscroll.app.service.HabitAlarmReceiver.schedule(this@UnscrollApplication) } }
        scope.launch {
            preferences.focus.collectLatest {
                focus.reconcile()
                val current=preferences.focus.first()
                FocusAlarmReceiver.schedule(this@UnscrollApplication,current,boot)
                UnscrollWidgets.updateFocus(this@UnscrollApplication)
                if(current.running) {
                    delay(current.remaining(SystemClock.elapsedRealtime(),boot))
                    focus.reconcile()
                }
            }
        }
        scope.launch {
            database.dao().limits().collectLatest { com.unscroll.app.widget.SummaryWidgets.update(this@UnscrollApplication,false) }
        }
        scope.launch {
            preferences.values.collectLatest { UnscrollWidgets.updateAll(this@UnscrollApplication,refreshUsage=false) }
        }
    }
}
