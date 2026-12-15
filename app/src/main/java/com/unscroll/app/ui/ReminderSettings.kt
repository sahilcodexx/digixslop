package com.unscroll.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalContext
import com.unscroll.app.data.Preferences
import com.unscroll.app.service.Reminders

@Composable internal fun ReminderSettings(preferences: Preferences,update: (Preferences)->Unit) {
    val context=LocalContext.current
    val latest by rememberUpdatedState(preferences)
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed=Reminders.allowed(context) }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed=Reminders.allowed(context)
        if(granted && pending!=null) update(if(pending=="focus") latest.copy(focusReminder=true) else latest.copy(limitReminders=true))
        pending=null
    }
    fun change(kind: String,enabled: Boolean) {
        if(enabled && Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {
            pending=kind; launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            update(if(kind=="focus") latest.copy(focusReminder=enabled) else latest.copy(limitReminders=enabled))
            allowed=Reminders.allowed(context)
        }
    }
    ContentPanel {
        Text("Reminders",style=MaterialTheme.typography.titleLarge)
        PreferenceSwitch("Allowance ending","A reminder near the end of a time allowance",preferences.limitReminders) { change("limits",it) }
        PreferenceSwitch("Focus complete","A reminder when a session finishes",preferences.focusReminder) { change("focus",it) }
        if(!allowed && (preferences.limitReminders || preferences.focusReminder)) Text("Notifications are off in Android settings.",style=MaterialTheme.typography.bodySmall)
        if(!allowed) TextButton(onClick={context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))}) { Text("Android notification settings") }
    }
}
