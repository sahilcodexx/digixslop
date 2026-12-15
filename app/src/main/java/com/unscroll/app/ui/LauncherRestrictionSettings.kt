package com.unscroll.app.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import com.unscroll.app.UnscrollApplication
import kotlinx.coroutines.launch

@Composable
internal fun LauncherRestrictionSettings() {
    val context=LocalContext.current
    val app=context.applicationContext as UnscrollApplication
    val restrictions=app.launcherRestrictions
    val status by restrictions.status.collectAsState()
    val shizuku by restrictions.shizuku.status.collectAsState()
    LaunchedEffect(Unit) { restrictions.refresh() }
    ContentPanel {
        Text("Launcher restrictions",style=MaterialTheme.typography.titleLarge)
        Text(status.message,style=MaterialTheme.typography.bodyMedium)
        Text("Optional system suspension also hides notifications and removes suspended apps from Recents. Your launcher chooses how its icons look. It applies only in this Android user/profile.",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(shizuku.message,style=MaterialTheme.typography.bodyMedium)
        if(!shizuku.authorized) {
            if(shizuku.running) Button(elevation=null,onClick={ restrictions.shizuku.requestPermission() }) { Text("Authorize Unscroll with Shizuku") }
            TextButton(onClick={
                val intent=context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    ?: Intent(Intent.ACTION_VIEW,Uri.parse("https://shizuku.rikka.app/guide/setup/"))
                context.startActivity(intent)
            }) { Text("Open Shizuku setup") }
        }
        Text("Shizuku must be started separately and authorized. In ADB mode, start it again after reboot. Release suspensions here before removing access.",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(elevation=null,enabled=status.available || status.enabled,onClick={
            app.scope.launch { restrictions.setEnabled(!status.enabled) }
        }) { Text(if(status.enabled) "Turn off launcher suspension" else "Enable launcher suspension") }
    }
}
