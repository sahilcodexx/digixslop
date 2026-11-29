package com.unscroll.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.data.DataManager
import kotlinx.coroutines.launch

@Composable fun DataScreen() {
    val app=LocalContext.current.applicationContext as UnscrollApplication
    val manager=remember { DataManager(app) }
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<android.net.Uri?>(null) }
    fun run(action: suspend ()->Unit) { scope.launch { busy=true; message=null; try { action(); message="Done. Your data stays under your control." } catch(e: Exception) { message="Couldn’t finish: ${e.message ?: "Please choose a valid file and try again."}" }; busy=false } }
    val backup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { run { manager.export(it,false) } } }
    val csv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { run { manager.export(it,true) } } }
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null) { pendingUri=uri; confirmation="restore" } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("Your data. Your choice.",style=MaterialTheme.typography.headlineMedium)
        Text("Save a local backup, move your data, or start fresh. Backups contain app usage history; keep them somewhere private.")
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it) }
        Button(enabled=!busy,onClick={backup.launch("unscroll-backup.json")},modifier=Modifier.fillMaxWidth()) { Text("Save JSON backup") }
        OutlinedButton(enabled=!busy,onClick={csv.launch("unscroll-usage.csv")},modifier=Modifier.fillMaxWidth()) {Text("Export usage as CSV")}
        OutlinedButton(enabled=!busy,onClick={restore.launch(arrayOf("application/json","text/plain","application/octet-stream"))},modifier=Modifier.fillMaxWidth()) {Text("Restore JSON backup")}
        HorizontalDivider()
        Text("Android still holds its own recent usage events. Deleted history may be imported again when you refresh insights.",style=MaterialTheme.typography.bodySmall)
        TextButton(enabled=!busy,onClick={confirmation="history"}) {Text("Delete imported usage & focus history")}
        TextButton(enabled=!busy,onClick={confirmation="reset"}) {Text("Reset all Unscroll data")}
    }
    confirmation?.let { action -> AlertDialog(onDismissRequest={confirmation=null},title={Text(when(action){"restore"->"Replace local data?";"reset"->"Start fresh?";else->"Delete history?"})},text={Text(if(action=="restore") "A valid backup replaces your usage, rules, preferences and focus history. Active timers are stopped." else "This deletes the selected local records. Save a backup first if you want to keep them.")},confirmButton={TextButton(onClick={confirmation=null; run { when(action){"restore"->manager.restore(requireNotNull(pendingUri));"reset"->manager.reset();else->manager.deleteHistory()} }}) {Text("Confirm")}},dismissButton={TextButton(onClick={confirmation=null}) {Text("Cancel")}}) }
}
