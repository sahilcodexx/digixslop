@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unscroll.app.data.*
import com.unscroll.app.domain.AppUsage
import com.unscroll.app.domain.UsageSnapshot
import com.unscroll.app.domain.durationLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime

private val limitWeekDays = listOf(
    DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY
)

internal fun parseRuleTime(text: String): Int? = runCatching {
    require(text.matches(Regex("\\d{2}:\\d{2}")))
    val time = LocalTime.parse(text)
    time.hour * 60 + time.minute
}.getOrNull()

@Composable internal fun AppSelectionSheet(apps: List<AppUsage>, selected: Set<String>, dismiss: () -> Unit, allowEmpty: Boolean = true, save: (Set<String>) -> Unit) {
    var selection by rememberSaveable { mutableStateOf(selected) }
    val choices = apps + selected.filter { pkg -> apps.none { it.packageName == pkg } }.map { AppUsage(it, "$it (not installed)", 0, 0) }
    var query by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose apps", style = MaterialTheme.typography.headlineSmall)
            AppSearchField(query, { query = it })
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(choices.filter { matchesAppSearch(it, query) }, key = { it.packageName }) { app ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(
                            Modifier.fillMaxWidth().toggleable(value = app.packageName in selection, role = Role.Checkbox, onValueChange = { checked ->
                                selection = if (checked) selection + app.packageName else selection - app.packageName
                            }).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppIcon(app.packageName, app.label)
                            Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Checkbox(checked = app.packageName in selection, onCheckedChange = null)
                        }
                    }
                }
            }
            if (selection.size > 100) Text("Choose up to 100 apps", color = MaterialTheme.colorScheme.error)
            Button(elevation = null, shapes = ButtonDefaults.shapes(), onClick = { save(selection) }, enabled = selection.size <= 100 && (allowEmpty || selection.isNotEmpty()), modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Text("Use ${selection.size} apps")
            }
            TextButton(onClick = dismiss, modifier = Modifier.align(Alignment.End)) { Text("Cancel") }
        }
    }
}

internal fun individualAppLimit(rules: List<LimitEntity>, packageName: String): LimitEntity? =
    rules.firstOrNull { it.mode != "SCHEDULE" && it.packages() == setOf(packageName) }

private fun ruleProgress(rule: LimitEntity, usage: UsageSnapshot): Float? = when (rule.mode) {
    "DAILY" -> if (!usage.available || rule.minutes <= 0) null else {
        val used = usage.apps.filter { it.packageName in rule.packages() }.sumOf { it.durationMs }
        (used.toFloat() / (rule.minutes * 60_000f)).coerceIn(0f, 1f)
    }
    "PERSISTENT" -> if (rule.minutes <= 0) null else (rule.usedMs.toFloat() / (rule.minutes * 60_000f)).coerceIn(0f, 1f)
    "OPENINGS" -> if (!usage.available || rule.minutes <= 0) null else {
        val opens = usage.apps.filter { it.packageName in rule.packages() }.sumOf { it.openings }
        (opens.toFloat() / rule.minutes.toFloat()).coerceIn(0f, 1f)
    }
    else -> null
}

@Composable internal fun LimitsScreen(model: UnscrollViewModel) {
    val rules by model.limits.collectAsStateWithLifecycle()
    val apps by model.installed.collectAsStateWithLifecycle()
    val application = LocalContext.current.applicationContext as com.unscroll.app.UnscrollApplication
    val safe by model.safePackages.collectAsStateWithLifecycle()
    val inventoryLoading by model.installedLoading.collectAsStateWithLifecycle()
    val usage by model.today.collectAsStateWithLifecycle()
    val context = LocalContext.current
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
    val editor = rules.firstOrNull { it.id == editingId }
    val connected = blockingEnabled()
    val ready = connected && usage.available
    val heroInk = featureContentColor(MaterialTheme.colorScheme, MaterialTheme.colorScheme.primaryContainer)
    val enabledCount = rules.count { it.enabled }
    val blockedNowCount = remember(rules, usage, safe) {
        rules.flatMap { it.packages() }.toSet().count { pkg ->
            pkg !in safe && application.habits.breakUntil(pkg) == null && restrictedApp(pkg, rules, usage)
        }
    }
    val usageByPkg = remember(usage) { usage.apps.associateBy { it.packageName } }
    val filtered = remember(apps, query, rules, usageByPkg) {
        apps.filter { matchesAppSearch(it, query) }
            .sortedWith(
                compareByDescending<AppUsage> { individualAppLimit(rules, it.packageName) != null }
                    .thenByDescending { usageByPkg[it.packageName]?.durationMs ?: 0L }
                    .thenBy { it.label.lowercase() }
            )
    }
    fun closeEditor() { editingId = null; selectedPackage = null; advancedPackages = emptySet(); advancedMode = null }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = LocalContentTopPadding.current, bottom = LocalContentBottomPadding.current),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Lilac hero card matching Today, Insights, and Focus
        item {
            Card(
                elevation = flatCardElevation(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = heroInk)
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = heroInk.copy(alpha = 0.10f), shape = CircleShape) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (ready) heroInk else heroInk.copy(alpha = 0.45f)))
                                    Text(if (ready) "Active" else "Setup needed", style = MaterialTheme.typography.labelMedium, color = heroInk)
                                }
                            }
                            Text(
                                if (rules.isEmpty()) "Set your boundaries." else "$enabledCount active",
                                style = MaterialTheme.typography.headlineMedium,
                                color = heroInk
                            )
                            Text(
                                when {
                                    blockedNowCount > 0 -> "$blockedNowCount locked right now"
                                    rules.isEmpty() -> "Time, opens, or schedules."
                                    else -> "${rules.size} total saved"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = heroInk.copy(alpha = 0.80f)
                            )
                        }
                        Buddy(Modifier.width(78.dp).height(106.dp), heroInk.copy(alpha = 0.14f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            Button(
                                onClick = { menu = true },
                                elevation = null,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.buttonColors(containerColor = heroInk, contentColor = contrastingInk(heroInk)),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New rule", style = MaterialTheme.typography.labelLarge)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.GroupWork, null) }, text = { Text("Shared allowance") }, onClick = { menu = false; advancedMode = "DAILY"; choosingAdvanced = true })
                                DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.TouchApp, null) }, text = { Text("Max opens / day") }, onClick = { menu = false; advancedMode = "OPENINGS"; choosingAdvanced = true })
                                DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.Schedule, null) }, text = { Text("Scheduled block") }, onClick = { menu = false; advancedMode = "SCHEDULE"; choosingAdvanced = true })
                            }
                        }
                    }
                }
            }
        }

        // Compact permission card when needed
        if (!ready) item {
            ContentPanel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.VerifiedUser, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Finish setup to enforce limits", style = MaterialTheme.typography.titleMedium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!connected) Button(elevation = null, shapes = ButtonDefaults.shapes(), onClick = { disclosure = true }, modifier = Modifier.weight(1f)) {
                        Text("Blocking")
                    }
                    if (!usage.available) Button(elevation = null, shapes = ButtonDefaults.shapes(), onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }, modifier = Modifier.weight(1f)) {
                        Text("Usage access")
                    }
                }
            }
        }

        // Tab pills with count
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill("Apps", !showSaved, { showSaved = false }, Modifier.weight(1f))
                ChoicePill(if (rules.isEmpty()) "Saved" else "Saved (${rules.size})", showSaved, { showSaved = true }, Modifier.weight(1f))
            }
        }

        if (showSaved) {
            if (rules.isEmpty()) item {
                ContentPanel {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.size(40.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.LockOpen, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Column {
                            Text("No limits yet", style = MaterialTheme.typography.titleMedium)
                            Text("Pick an app or tap New rule above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            items(rules, key = { "rule_${it.id}" }) { rule ->
                val isSafe = rule.packages().all { it in safe }
                val onBreak = application.habits.breakUntil(rule.packageName) != null
                val blocked = !isSafe && !onBreak && restrictedApp(rule.packageName, listOf(rule), usage)
                val progress = ruleProgress(rule, usage)
                ContentPanel(
                    modifier = Modifier
                        .animateItem(fadeInSpec = AppMotion.fastEffectsSpec(), placementSpec = AppMotion.defaultSpatialSpec(), fadeOutSpec = AppMotion.fastEffectsSpec())
                        .clickable { editingId = rule.id; selectedPackage = null }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppIcon(rule.packageName, rule.label, grayscale = blocked, size = 44.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(rule.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    when {
                                        isSafe -> "Always allowed"
                                        onBreak -> "Break active"
                                        blocked -> "Locked"
                                        rule.enabled -> rule.summary()
                                        else -> "Paused"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (rule.packages().size > 1) {
                                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape) {
                                        Text("${rule.packages().size} apps", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { removing = rule }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, "Remove ${rule.label}", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { model.saveLimit(rule.copy(enabled = it)) },
                            colors = flatSwitchColors(),
                            modifier = Modifier.semantics { contentDescription = "Limit for ${rule.label}" }
                        )
                    }
                    if (progress != null && rule.enabled) {
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                            Box(
                                Modifier.fillMaxWidth(progress.coerceAtLeast(0.03f)).fillMaxHeight().clip(CircleShape)
                                    .background(if (blocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary)
                            )
                        }
                    }
                }
            }
        } else {
            item { AppSearchField(query, { query = it }) }
            if (filtered.isEmpty()) item {
                ContentPanel {
                    Text(
                        if (inventoryLoading) "Reading installed apps…"
                        else if (query.isNotBlank()) "No matching apps"
                        else "No selectable apps",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (filtered.isNotEmpty()) item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
                    Column {
                        filtered.forEachIndexed { index, app ->
                            val existing = individualAppLimit(rules, app.packageName)
                            val onBreak = application.habits.breakUntil(app.packageName) != null
                            val isSafe = app.packageName in safe
                            val blocked = !isSafe && !onBreak && restrictedApp(app.packageName, rules, usage)
                            val todayMs = usageByPkg[app.packageName]?.durationMs ?: 0L
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable(enabled = !isSafe) { selectedPackage = app.packageName; editingId = existing?.id }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIcon(app.packageName, app.label, grayscale = blocked, size = 44.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(app.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(
                                        when {
                                            isSafe -> "Always allowed"
                                            onBreak -> "Break active"
                                            blocked -> "Locked"
                                            existing != null -> if (existing.enabled) existing.summary() else "Paused"
                                            usage.available && todayMs > 0L -> "${durationLabel(todayMs)} today"
                                            else -> "No limit"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!isSafe) Surface(
                                    shape = CircleShape,
                                    color = if (existing != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Text(
                                        if (existing == null) "Set" else "Edit",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            if (index < filtered.lastIndex) {
                                HorizontalDivider(Modifier.padding(start = 72.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Calls, Settings, launcher & keyboard stay accessible.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (disclosure) AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { disclosure = false },
        title = { Text("Optional app-blocking access") },
        text = { Text("digixslop uses Android Accessibility to detect app changes and show your blocking screen. It does not read screen content, messages, passwords or screenshots. All data stays on this device. You can disable the service in Android Settings at any time.") },
        confirmButton = { TextButton(onClick = { disclosure = false; context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Agree and open settings") } },
        dismissButton = { TextButton(onClick = { disclosure = false }) { Text("Not now") } }
    )

    if ((editingId == null || editor != null) && (selectedPackage != null || editor != null || advancedPackages.isNotEmpty())) {
        LimitEditor(
            editor, apps, model, ::closeEditor,
            initialPackages = selectedPackage?.let { setOf(it) } ?: advancedPackages,
            initialMode = advancedMode ?: "PERSISTENT",
            simple = selectedPackage != null || (editor != null && editor.mode != "SCHEDULE" && editor.packages().size == 1),
            saved = {
                if (selectedPackage == null && (advancedMode != null || editor?.mode == "SCHEDULE" || (editor?.packages()?.size ?: 0) > 1)) showSaved = true
                closeEditor()
            }
        )
    }
    if (choosingAdvanced) AppSelectionSheet(apps, emptySet(), { choosingAdvanced = false; advancedMode = null }, allowEmpty = false) {
        advancedPackages = it; choosingAdvanced = false
    }
    removing?.let { rule ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { removing = null },
            title = { Text("Remove ${rule.label}?") },
            text = { Text("Other active restrictions still apply.") },
            confirmButton = {
                Button(
                    elevation = null,
                    shapes = ButtonDefaults.shapes(),
                    onClick = { model.deleteLimit(rule.id); removing = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } }
        )
    }
}

@Composable internal fun LimitEditor(
    rule: LimitEntity?,
    apps: List<AppUsage>,
    model: UnscrollViewModel,
    dismiss: () -> Unit,
    initialPackages: Set<String>,
    initialMode: String,
    simple: Boolean,
    saved: () -> Unit
) {
    var selected by rememberSaveable { mutableStateOf(rule?.packages() ?: initialPackages) }
    var title by rememberSaveable { mutableStateOf(rule?.label ?: "") }
    var mode by rememberSaveable { mutableStateOf(rule?.mode ?: initialMode) }
    var minutes by rememberSaveable { mutableStateOf((rule?.minutes ?: if (initialMode == "OPENINGS") 20 else 30).toString()) }
    var days by rememberSaveable { mutableIntStateOf(rule?.days ?: 127) }
    var startMinute by rememberSaveable { mutableIntStateOf(rule?.startMinute ?: 1320) }
    var endMinute by rememberSaveable { mutableIntStateOf(rule?.endMinute ?: 420) }
    var editingTime by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!saving) dismiss() },
        title = { Text(if (simple) "App limit" else if (rule == null) "New rule" else "Edit rule") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (simple) {
                    val pkg = selected.first()
                    val label = apps.firstOrNull { it.packageName == pkg }?.label ?: rule?.label ?: pkg
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppIcon(pkg, label)
                        Text(label, style = MaterialTheme.typography.titleLarge)
                    }
                } else {
                    Surface(
                        onClick = { choosing = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${selected.size} apps selected", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp))
                        }
                    }
                    TextField(value = title, onValueChange = { title = it.take(512) }, label = { Text("Name (optional)") }, singleLine = true, colors = flatTextFieldColors(), shape = MaterialTheme.shapes.medium)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("DAILY" to "Reset daily", "PERSISTENT" to "Until I change it", "OPENINGS" to "Max opens / day", "SCHEDULE" to "Scheduled hours").forEach { (value, label) ->
                            ChoicePill(label, mode == value, { mode = value }, Modifier.fillMaxWidth())
                        }
                    }
                }
                if (mode == "SCHEDULE") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        limitWeekDays.forEach { day ->
                            val bit = 1 shl (day.value - 1)
                            val on = days and bit != 0
                            ToggleButton(
                                checked = on,
                                onCheckedChange = { days = days xor bit },
                                shapes = ToggleButtonDefaults.shapes(),
                                elevation = null,
                                contentPadding = PaddingValues(0.dp),
                                colors = ToggleButtonDefaults.toggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkedContainerColor = MaterialTheme.colorScheme.onSurface,
                                    checkedContentColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier.weight(1f).height(38.dp).semantics { contentDescription = day.name.lowercase().replaceFirstChar(Char::uppercase) }
                            ) {
                                Text(day.name.take(1), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { editingTime = true },
                            elevation = null,
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) { Text("%02d:%02d".format(startMinute / 60, startMinute % 60), style = MaterialTheme.typography.titleMedium) }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalButton(
                            onClick = { editingTime = false },
                            elevation = null,
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) { Text("%02d:%02d".format(endMinute / 60, endMinute % 60), style = MaterialTheme.typography.titleMedium) }
                    }
                    Text("Overnight hours continue into next day.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    TextField(
                        value = minutes,
                        onValueChange = { minutes = it.filter(Char::isDigit).take(4) },
                        label = {
                            Text(when {
                                mode == "OPENINGS" -> "Opens per day"
                                selected.size > 1 -> "Shared minutes"
                                else -> "Allowed minutes"
                            })
                        },
                        supportingText = { Text(if (mode == "OPENINGS") "1–1440 opens" else "1–1440 minutes") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = flatTextFieldColors(),
                        shape = MaterialTheme.shapes.medium
                    )
                    if (mode == "OPENINGS") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 40).forEach { value -> ChoicePill("$value", minutes == value.toString(), { minutes = value.toString() }, Modifier.weight(1f)) }
                        }
                    } else if (simple) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 60).forEach { value -> ChoicePill("${value}m", minutes == value.toString(), { minutes = value.toString() }, Modifier.weight(1f)) }
                        }
                        PreferenceSwitch("Reset daily", if (mode == "DAILY") "Unlocks at midnight" else "Stays locked until changed", mode == "DAILY") {
                            mode = if (it) "DAILY" else "PERSISTENT"
                        }
                    }
                    if (mode == "PERSISTENT" && rule?.mode == "PERSISTENT") {
                        Text("${durationLabel(rule.usedMs)} used so far", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(elevation = null, shapes = ButtonDefaults.shapes(), enabled = !saving, onClick = {
                val number = minutes.toIntOrNull()
                error = when {
                    selected.isEmpty() -> "Choose at least one app"
                    mode != "SCHEDULE" && (number == null || number !in 1..1440) -> if (mode == "OPENINGS") "Enter 1–1440 opens" else "Enter 1–1440 minutes"
                    mode == "SCHEDULE" && (days == 0 || startMinute == endMinute) -> "Choose days and different start/end times"
                    else -> null
                }
                if (error == null) scope.launch {
                    saving = true
                    try {
                        val first = selected.sorted().first()
                        val label = title.trim().ifBlank { if (selected.size == 1) apps.firstOrNull { it.packageName == first }?.label ?: first else "${selected.size} apps" }
                        model.persistLimit((rule ?: LimitEntity(packageName = first, label = label, minutes = 30)).copy(
                            packageName = first,
                            label = label,
                            mode = mode,
                            minutes = number?.takeIf { it in 1..1440 } ?: 30,
                            members = (selected - first).sorted().joinToString(","),
                            days = days.takeIf { it > 0 } ?: 127,
                            startMinute = startMinute,
                            endMinute = endMinute
                        ))
                        saved()
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { error = "Couldn’t save. Your changes are still here." }
                    finally { saving = false }
                }
            }) { Text(if (saving) "Saving…" else "Save") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = dismiss) { Text("Cancel") } }
    )

    if (choosing) AppSelectionSheet(apps, selected, { choosing = false }) { selected = it; choosing = false }
    editingTime?.let { isStart ->
        TimeChoiceDialog(
            title = if (isStart) "Start time" else "End time",
            initialMinutes = if (isStart) startMinute else endMinute,
            otherMinutes = if (isStart) endMinute else startMinute,
            sameError = "Choose different start and end times.",
            onDismiss = { editingTime = null },
            onSave = { value ->
                if (isStart) startMinute = value else endMinute = value
                editingTime = null
            }
        )
    }
}
