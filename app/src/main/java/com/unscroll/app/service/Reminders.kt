package com.unscroll.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.data.LimitEntity
import com.unscroll.app.domain.durationLabel
import com.unscroll.app.widget.UnscrollWidgets
import kotlinx.coroutines.flow.first
import java.time.LocalDate

object Reminders {
    fun allowed(context: Context)=NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT<33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)

    private fun post(context: Context,id: Int,title: String,message: String,page: String): Boolean {
        if(!allowed(context)) return false
        val manager=context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("reminders","Focus and limit reminders",NotificationManager.IMPORTANCE_DEFAULT))
        return try {
            manager.notify(id,NotificationCompat.Builder(context,"reminders")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message)).setAutoCancel(true)
                .setContentIntent(UnscrollWidgets.open(context,page)).build())
            true
        } catch(_: SecurityException) { false }
    }
    fun openings(context: Context,pkg: String,label: String,count: Int) {
        val cache=context.getSharedPreferences("reminders",Context.MODE_PRIVATE)
        val key="openings_$pkg"
        val now=System.currentTimeMillis()
        if(now-cache.getLong(key,0)<3_600_000L) return
        if(post(context,(pkg.hashCode() and 0x3fffffff)+2000,"A moment to pause","You’ve opened $label $count times in the last hour.","Habits")) cache.edit().putLong(key,now).apply()
    }
    fun bedtime(context: Context) {
        val cache=context.getSharedPreferences("reminders",Context.MODE_PRIVATE)
        val today=LocalDate.now().toString()
        if(cache.getString("bedtime",null)==today) return
        if(post(context,491,"Time to wind down","Your bedtime routine starts in a few minutes.","Habits")) cache.edit().putString("bedtime",today).apply()
    }
    suspend fun focus(app: UnscrollApplication) {
        if(app.preferences.values.first().focusReminder) post(app,480,"Focus complete","Your quiet time is complete. Take a moment before continuing.","Focus")
    }
    fun budget(context: Context,rule: LimitEntity,remaining: Long) {
        val cache=context.getSharedPreferences("reminders",Context.MODE_PRIVATE)
        val key="budget_${rule.id}"
        val tag="${rule.mode}:${if(rule.mode=="DAILY") LocalDate.now() else "persistent"}:${rule.minutes}"
        if(cache.getString(key,null)==tag) return
        val time=if(remaining<60_000) "Less than a minute" else durationLabel(remaining)
        if(post(context,(rule.id.hashCode() and 0x3fffffff)+1000,"${rule.label} allowance","$time remaining.","Limits")) cache.edit().putString(key,tag).apply()
    }
}
