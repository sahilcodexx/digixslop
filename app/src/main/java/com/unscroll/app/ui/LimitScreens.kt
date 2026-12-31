@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.unscroll.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.data.*
import com.unscroll.app.domain.AppUsage
import com.unscroll.app.domain.durationLabel
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.time.DayOfWeek
import java.time.LocalTime

internal fun parseRuleTime(text: String): Int? = runCatching {
    require(text.matches(Regex("\\d{2}:\\d{2}")))
    val time=LocalTime.parse(text)
    time.hour*60+time.minute
}.getOrNull()

@Composable internal fun AppSelectionSheet(apps: List<AppUsage>,selected: Set<String>,dismiss: ()->Unit,allowEmpty: Boolean=true,save: (Set<String>)->Unit) {
    var selection by rememberSaveable { mutableStateOf(selected) }
    val choices=apps+selected.filter { pkg -> apps.none { it.packageName==pkg } }.map { AppUsage(it,"$it (not installed)",0,0) }
    var query by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest=dismiss) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Choose apps",style=MaterialTheme.typography.headlineSmall)
            AppSearchField(query,{query=it})
            LazyColumn(Modifier.fillMaxWidth().weight(1f,fill=false).heightIn(max=360.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(choices.filter { matchesAppSearch(it,query) },key={it.packageName}) { app ->
                    Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceContainer) {
                        Row(Modifier.fillMaxWidth().toggleable(value=app.packageName in selection,role=Role.Checkbox,onValueChange={ checked ->
                            selection=if(checked) selection+app.packageName else selection-app.packageName
                        }).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            AppIcon(app.packageName,app.label)
                            Text(app.label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
                            Checkbox(checked=app.packageName in selection,onCheckedChange=null)
                        }
                    }
                }
            }
            if(selection.size>100) Text("Choose up to 100 apps",color=MaterialTheme.colorScheme.error)
            Button(onClick={save(selection)},enabled=selection.size<=100 && (allowEmpty || selection.isNotEmpty()),modifier=Modifier.fillMaxWidth()) { Text("Use ${selection.size} apps") }
            TextButton(onClick=dismiss,modifier=Modifier.align(Alignment.End)) { Text("Cancel") }
        }
    }
}

internal fun individualAppLimit(rules: List<LimitEntity>,packageName: String): LimitEntity? =
    rules.firstOrNull { it.mode!="SCHEDULE" && it.packages()==setOf(packageName) }

@Composable internal fun LimitsScreen(model: UnscrollViewModel) {
    val rules by model.limits.collectAsStateWithLifecycle()
    val apps by model.installed.collectAsStateWithLifecycle()
    val application=LocalContext.current.applicationContext as com.unscroll.app.UnscrollApplication
    val habitSettings by application.habits.settings.collectAsStateWithLifecycle()
    val habitRevision by application.habits.events.collectAsStateWithLifecycle()
    val safe=remember(habitSettings,habitRevision) { com.unscroll.app.service.protectedPackages(application) }
    val inventoryLoading by model.installedLoading.collectAsStateWithLifecycle()
    val usage by model.today.collectAsStateWithLifecycle()
    val context=LocalContext.current
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var showSaved by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var advancedMode by rememberSaveable { mutableStateOf<String?>(null) }
    var advancedPackages by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var choosingAdvanced by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<LimitEntity?>(null) }
    var disclosure by rememberSaveable { mutableStateOf(false) }
    val editor=rules.firstOrNull { it.id==editingId }
    val connected=blockingEnabled()
    fun closeEditor() { editingId=null; selectedPackage=null; advancedPackages=emptySet(); advancedMode=null }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(start=16.dp,end=16.dp,top=LocalContentTopPadding.current,bottom=LocalContentBottomPadding.current),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("App limits",style=MaterialTheme.typography.titleLarge)
                }
                Box {
                    IconButton(onClick={menu=true}) { Icon(Icons.Rounded.MoreVert,"Shared allowances and schedules") }
                    DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                        DropdownMenuItem(text={Text("Shared allowance")},onClick={menu=false; advancedMode="DAILY"; choosingAdvanced=true})
                        DropdownMenuItem(text={Text("Scheduled blocking")},onClick={menu=false; advancedMode="SCHEDULE"; choosingAdvanced=true})
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                ChoicePill("Apps",!showSaved,{showSaved=false},Modifier.weight(1f))
                ChoicePill("Saved limits",showSaved,{showSaved=true},Modifier.weight(1f))
            }
        }
        if(!connected || !usage.available) item {
            ContentPanel(color=MaterialTheme.colorScheme.primaryContainer) {
                Text("Finish blocking setup",style=MaterialTheme.typography.titleMedium)
                if(!connected) TextButton(onClick={disclosure=true}) { Text("Enable app blocking") }
                if(!usage.available) TextButton(onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}) { Text("Connect usage access") }
                Text("These permissions are needed to enforce time limits.",style=MaterialTheme.typography.bodySmall)
            }
        }
        if(showSaved) {
            if(rules.isEmpty()) item { Text("No limits yet. Choose an app from Apps to get started.") }
            item { Text("Your limits",style=MaterialTheme.typography.titleLarge) }
            items(rules,key={"rule_${it.id}"}) { rule ->
                ContentPanel(modifier=Modifier.animateItem(fadeInSpec=AppMotion.fastEffectsSpec(),placementSpec=AppMotion.defaultSpatialSpec(),fadeOutSpec=AppMotion.fastEffectsSpec())) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        AppIcon(rule.packageName,rule.label,grayscale=rule.packageName !in safe && application.habits.breakUntil(rule.packageName)==null && restrictedApp(rule.packageName,listOf(rule),usage))
                        Column(Modifier.weight(1f)) {
                            Text(rule.label,style=MaterialTheme.typography.titleMedium)
                            Text(if(rule.packages().all { it in safe }) "Always allowed" else if(application.habits.breakUntil(rule.packageName)!=null) "Short break active" else if(rule.enabled) rule.summary() else "Paused",style=MaterialTheme.typography.bodyMedium)
                            if(rule.packages().size>1) Text("${rule.packages().size} apps",style=MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked=rule.enabled,onCheckedChange={model.saveLimit(rule.copy(enabled=it))},colors=flatSwitchColors(),modifier=Modifier.semantics { contentDescription="Limit for ${rule.label}" })
                    }
                    Row {
                        TextButton(onClick={editingId=rule.id; selectedPackage=null}) { Text("Edit") }
                        TextButton(onClick={removing=rule}) { Text("Remove") }
                    }
                }
            }
        }
        if(!showSaved) {
        item {
            AppSearchField(query,{query=it})
        }
        val filtered=apps.filter { matchesAppSearch(it,query) }
        if(filtered.isEmpty()) item {
            Text(if(inventoryLoading) "Reading installed apps…" else if(query.isNotBlank()) "No matching apps" else "No selectable apps found")
        }
        items(filtered,key={"app_${it.packageName}"}) { app ->
            val existing=individualAppLimit(rules,app.packageName)
            val onBreak=application.habits.breakUntil(app.packageName)!=null
            val blocked=app.packageName !in safe && !onBreak && restrictedApp(app.packageName,rules,usage)
            Surface(modifier=Modifier.animateItem(fadeInSpec=AppMotion.fastEffectsSpec(),placementSpec=AppMotion.defaultSpatialSpec(),fadeOutSpec=AppMotion.fastEffectsSpec()),color=MaterialTheme.colorScheme.surfaceContainer,shape=MaterialTheme.shapes.large) {
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    AppIcon(app.packageName,app.label,grayscale=blocked)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(app.label,style=MaterialTheme.typography.titleMedium)
                        Text(if(app.packageName in safe) "Always allowed" else if(onBreak) "Short break active" else if(blocked) "Blocked" else if(existing!=null) if(existing.enabled) existing.summary() else "Limit paused"
                            else if(usage.available) "${durationLabel(usage.apps.firstOrNull { it.packageName==app.packageName }?.durationMs ?: 0)} used today" else "No limit set",style=MaterialTheme.typography.bodySmall)
                    }
                    TextButton(enabled=app.packageName !in safe,onClick={selectedPackage=app.packageName; editingId=existing?.id}) { Text(if(existing==null) "Set limit" else "Edit limit") }
                }
            }
        }
        }
        item { Text("Essential system apps stay accessible.",style=MaterialTheme.typography.bodySmall) }
    }
    if(disclosure) AlertDialog(containerColor=MaterialTheme.colorScheme.surfaceContainer,onDismissRequest={disclosure=false},title={Text("Optional app-blocking access")},text={Text("digixslop uses Android Accessibility to detect app changes and show your blocking screen. It does not read screen content, messages, passwords or screenshots. All data stays on this device. You can disable the service in Android Settings at any time.")},confirmButton={TextButton(onClick={disclosure=false; context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}) { Text("Agree and open settings") }},dismissButton={TextButton(onClick={disclosure=false}) { Text("Not now") }})
    if((editingId==null || editor!=null) && (selectedPackage!=null || editor!=null || advancedPackages.isNotEmpty())) {
        LimitEditor(editor,apps,model,::closeEditor,
            initialPackages=selectedPackage?.let { setOf(it) } ?: advancedPackages,
            initialMode=advancedMode ?: "PERSISTENT",
            simple=selectedPackage!=null || (editor!=null && editor.mode!="SCHEDULE" && editor.packages().size==1),
            saved={ if(selectedPackage==null && (advancedMode!=null || editor?.mode=="SCHEDULE" || (editor?.packages()?.size ?: 0)>1)) showSaved=true; closeEditor() })
    }
    if(choosingAdvanced) AppSelectionSheet(apps,emptySet(),{choosingAdvanced=false; advancedMode=null},allowEmpty=false) { advancedPackages=it; choosingAdvanced=false }
    removing?.let { rule -> AlertDialog(containerColor=MaterialTheme.colorScheme.surfaceContainer,onDismissRequest={removing=null},title={Text("Remove ${rule.label}?")},text={Text("This limit will be removed. Other restrictions still apply.")},confirmButton={Button(onClick={model.deleteLimit(rule.id); removing=null},colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError)) { Text("Remove limit") }},dismissButton={TextButton(onClick={removing=null}) { Text("Cancel") }}) }
}

@Composable internal fun LimitEditor(rule: LimitEntity?,apps: List<AppUsage>,model: UnscrollViewModel,dismiss: ()->Unit,initialPackages: Set<String>,initialMode: String,simple: Boolean,saved: ()->Unit) {
    var selected by rememberSaveable { mutableStateOf(rule?.packages() ?: initialPackages) }
    var title by rememberSaveable { mutableStateOf(rule?.label ?: "") }
    var mode by rememberSaveable { mutableStateOf(rule?.mode ?: initialMode) }
    var minutes by rememberSaveable { mutableStateOf((rule?.minutes ?: 30).toString()) }
    var days by rememberSaveable { mutableIntStateOf(rule?.days ?: 127) }
    var start by rememberSaveable { mutableStateOf("%02d:%02d".format((rule?.startMinute ?: 1320)/60,(rule?.startMinute ?: 1320)%60)) }
    var end by rememberSaveable { mutableStateOf("%02d:%02d".format((rule?.endMinute ?: 420)/60,(rule?.endMinute ?: 420)%60)) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    AlertDialog(containerColor=MaterialTheme.colorScheme.surfaceContainer,onDismissRequest={if(!saving) dismiss()},title={Text(if(simple) "App time limit" else if(rule==null) "Add restriction" else "Edit restriction")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            if(simple) {
                val pkg=selected.first()
                val label=apps.firstOrNull { it.packageName==pkg }?.label ?: rule?.label ?: pkg
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    AppIcon(pkg,label)
                    Text(label,style=MaterialTheme.typography.titleLarge)
                }
            } else {
                TextButton(onClick={choosing=true}) { Text("${selected.size} apps selected") }
                Text(apps.filter { it.packageName in selected }.joinToString { it.label }.ifBlank { selected.joinToString() },style=MaterialTheme.typography.bodySmall)
                TextField(value=title,onValueChange={title=it.take(512)},label={Text("Name (optional)")},singleLine=true,colors=flatTextFieldColors(),shape=MaterialTheme.shapes.medium)
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf("DAILY" to "Reset daily","PERSISTENT" to "Until I change it","SCHEDULE" to "Scheduled hours").forEach { (value,label) ->
                        ChoicePill(label,mode==value,{mode=value},Modifier.fillMaxWidth())
                    }
                }
            }
            if(mode=="SCHEDULE") {
                FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val bit=1 shl (day.value-1)
                        FilterChip(selected=days and bit!=0,onClick={days=days xor bit},label={Text(day.name.take(3).lowercase().replaceFirstChar(Char::uppercase))})
                    }
                }
                TextField(value=start,onValueChange={start=it.take(5)},label={Text("Start (HH:mm)")},singleLine=true,colors=flatTextFieldColors(),shape=MaterialTheme.shapes.medium)
                TextField(value=end,onValueChange={end=it.take(5)},label={Text("End (HH:mm)")},singleLine=true,colors=flatTextFieldColors(),shape=MaterialTheme.shapes.medium)
                Text("Overnight hours continue into the next day. Times follow your phone’s time zone.",style=MaterialTheme.typography.bodySmall)
            } else {
                TextField(value=minutes,onValueChange={minutes=it.filter(Char::isDigit).take(4)},label={Text(if(selected.size>1) "Shared allowance (minutes)" else "Allowed time (minutes)")},supportingText={Text("1–1440 minutes")},singleLine=true,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number),colors=flatTextFieldColors(),shape=MaterialTheme.shapes.medium)
                if(simple) {
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        listOf(15,30,60).forEach { value -> ChoicePill("$value min",minutes==value.toString(),{minutes=value.toString()},Modifier.weight(1f)) }
                    }
                    PreferenceSwitch("Reset daily",if(mode=="DAILY") "Unlocks at midnight" else "Stays blocked until you add time",mode=="DAILY") { mode=if(it) "DAILY" else "PERSISTENT" }
                }
                Text(if(simple) "This app is blocked when its allowed time is used."
                    else if(mode=="DAILY") "Resets at local midnight." else "No automatic reset. Increase the allowance to unlock after it is used.",style=MaterialTheme.typography.bodySmall)
                if(mode=="PERSISTENT" && rule?.mode=="PERSISTENT") Text("${durationLabel(rule.usedMs)} already used",style=MaterialTheme.typography.bodySmall)
            }
            error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        }
    },confirmButton={Button(enabled=!saving,onClick={
        val number=minutes.toIntOrNull()
        val from=parseRuleTime(start); val until=parseRuleTime(end)
        error=when {
            selected.isEmpty() -> "Choose at least one app"
            mode!="SCHEDULE" && (number==null || number !in 1..1440) -> "Enter 1–1440 minutes"
            mode=="SCHEDULE" && (days==0 || from==null || until==null || from==until) -> "Choose days and different valid start/end times"
            else -> null
        }
        if(error==null) scope.launch {
            saving=true
            try {
                val first=selected.sorted().first()
                val label=title.trim().ifBlank { if(selected.size==1) apps.firstOrNull { it.packageName==first }?.label ?: first else "${selected.size} apps" }
                model.persistLimit((rule ?: LimitEntity(packageName=first,label=label,minutes=30)).copy(packageName=first,label=label,mode=mode,minutes=number?.takeIf { it in 1..1440 } ?: 30,members=(selected-first).sorted().joinToString(","),days=days.takeIf { it>0 } ?: 127,startMinute=from ?: 1320,endMinute=until ?: 420))
                saved()
            } catch(cancel: CancellationException) { throw cancel }
            catch(_: Exception) { error="Couldn’t save. Your changes are still here." }
            finally { saving=false }
        }
    }) { Text(if(saving) "Saving…" else if(simple) "Save limit" else "Save restriction") }},dismissButton={TextButton(enabled=!saving,onClick=dismiss) { Text("Cancel") }})
    if(choosing) AppSelectionSheet(apps,selected,{choosing=false}) { selected=it; choosing=false }
}
