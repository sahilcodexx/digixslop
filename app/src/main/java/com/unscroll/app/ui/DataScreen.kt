@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.data.DataManager
import kotlinx.coroutines.launch

@Composable fun DataScreen(model: UnscrollViewModel) {
    val app=LocalContext.current.applicationContext as UnscrollApplication
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val manager=remember { DataManager(app) }
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var pendingRetention by remember { mutableStateOf<Int?>(null) }
    var pendingUri by remember { mutableStateOf<android.net.Uri?>(null) }
    fun run(action: suspend ()->Unit) { scope.launch { busy=true; message=null; try { action(); message="Done. Your data stays under your control." } catch(e: Exception) { message="Couldn’t finish: ${e.message ?: "Please choose a valid file and try again."}" }; busy=false } }
    val backup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { run { manager.export(it,false) } } }
    val csv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { run { manager.export(it,true) } } }
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null) { pendingUri=uri; confirmation="restore" } }
    ScreenColumn {
        PageBanner("Keep what matters.","Your data stays yours. Backups contain usage history, so store them privately.",MaterialTheme.colorScheme.tertiaryContainer)
        if(busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Working on your data…",style=MaterialTheme.typography.bodySmall) }
        message?.let { Text(it,modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite },style=MaterialTheme.typography.bodyMedium) }
        ContentPanel {
            SettingsLink("Save a backup",Icons.Rounded.SaveAlt,{backup.launch("unscroll-backup.json")},"JSON file with your local data",enabled=!busy)
            SettingsLink("Export usage",Icons.Rounded.TableChart,{csv.launch("unscroll-usage.csv")},"CSV file for a spreadsheet",enabled=!busy)
            SettingsLink("Restore a backup",Icons.Rounded.Restore,{restore.launch(arrayOf("application/json","text/plain","application/octet-stream"))},"Replaces current local data",enabled=!busy)
        }
        preferences?.let { p ->
            ContentPanel {
                Text("Keep usage history",style=MaterialTheme.typography.titleMedium)
                Text("Auto-deletes older saved days.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(90 to "3 mo",180 to "6 mo",365 to "1 yr",0 to "All").forEach { (days,label) ->
                        ChoicePill(label,p.retentionDays==days,{
                            if(days==p.retentionDays) return@ChoicePill
                            if(days>0 && (p.retentionDays==0 || days<p.retentionDays)) { pendingRetention=days; confirmation="retention" }
                            else model.applyRetention(days)
                        },Modifier.weight(1f))
                    }
                }
            }
        }
        ContentPanel {
            Text("A fresh start",style=MaterialTheme.typography.titleMedium)
            Text("Android keeps recent events and may re-import deleted days.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(enabled=!busy,onClick={confirmation="history"},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)) {Text("Delete usage & focus history")}
            TextButton(enabled=!busy,onClick={confirmation="reset"},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)) {Text("Reset all digixslop data")}
        }
    }
    confirmation?.let { action -> AlertDialog(onDismissRequest={confirmation=null; pendingRetention=null},title={Text(when(action){"restore"->"Replace local data?";"reset"->"Start fresh?";"retention"->"Shorten history window?";else->"Delete history?"})},text={Text(when(action){"restore"->"A valid backup replaces your usage, rules, preferences and focus history. Active timers are stopped.";"retention"->"Saved usage older than ${pendingRetention} days will be permanently deleted from this phone.";else->"This deletes the selected local records. Save a backup first if you want to keep them."})},confirmButton={Button(elevation=null,shapes=ButtonDefaults.shapes(),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError),onClick={val chosen=pendingRetention; confirmation=null; pendingRetention=null; run { when(action){"restore"->manager.restore(requireNotNull(pendingUri));"reset"->manager.reset();"retention"->chosen?.let { model.applyRetention(it) };else->manager.deleteHistory()} }}) {Text(when(action) { "restore" -> "Replace data"; "reset" -> "Reset all data"; "retention" -> "Apply limit"; else -> "Delete history" })}},dismissButton={TextButton(onClick={confirmation=null; pendingRetention=null}) {Text("Cancel")}}) }
}
