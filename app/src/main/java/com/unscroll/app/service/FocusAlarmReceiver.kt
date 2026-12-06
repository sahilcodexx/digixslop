package com.unscroll.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.domain.FocusClock
import com.unscroll.app.widget.UnscrollWidgets
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class FocusAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        val pending=goAsync()
        val app=context.applicationContext as UnscrollApplication
        app.scope.launch {
            try { withTimeout(8_000) { app.focus.reconcile(); UnscrollWidgets.updateFocus(app) } }
            finally { pending.finish() }
        }
    }

    companion object {
        fun schedule(context: Context,clock: FocusClock,boot: Int) {
            val alarm=context.getSystemService(AlarmManager::class.java)
            val intent=PendingIntent.getBroadcast(context,481,Intent(context,FocusAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if(clock.running && clock.bootId==boot) {
                // Inexact wake-up needs no special alarm permission; elapsed time stays authoritative.
                alarm.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime()+clock.remaining(SystemClock.elapsedRealtime(),boot),intent)
            } else alarm.cancel(intent)
        }
    }
}
