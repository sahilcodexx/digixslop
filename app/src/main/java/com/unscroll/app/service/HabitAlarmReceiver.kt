package com.unscroll.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.unscroll.app.UnscrollApplication
import java.time.ZonedDateTime

class HabitAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        val app=context.applicationContext as UnscrollApplication
        if(intent.action==ACTION_REMIND) {
            val p=app.habits.settings.value
            val now=ZonedDateTime.now()
            val minute=now.hour*60+now.minute
            val remaining=(p.start-minute+1440)%1440
            if(p.bedtime && p.apps.isNotEmpty() && remaining in 1..5) Reminders.bedtime(app)
        }
        schedule(app)
        app.launcherRestrictions.refresh()
    }
    companion object {
        const val ACTION_REMIND="com.unscroll.app.BEDTIME_REMINDER"
        fun schedule(app: UnscrollApplication) {
            val manager=app.getSystemService(AlarmManager::class.java)
            val pending=PendingIntent.getBroadcast(app,483,Intent(app,HabitAlarmReceiver::class.java).setAction(ACTION_REMIND),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val p=app.habits.settings.value
            if(!p.bedtime || p.apps.isEmpty()) { manager.cancel(pending);return }
            val now=ZonedDateTime.now()
            val minute=(p.start-5+1440)%1440
            var next=now.toLocalDate().atTime(minute/60,minute%60).atZone(now.zone)
            if(!next.isAfter(now)) next=next.plusDays(1)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toInstant().toEpochMilli(),pending)
        }
    }
}
