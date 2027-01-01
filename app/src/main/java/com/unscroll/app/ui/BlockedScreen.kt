@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable internal fun BlockedScreen(
    label: String,
    reason: String,
    home: () -> Unit,
    limits: () -> Unit,
    manageLabel: String = "Manage limits",
    packageName: String? = null,
    intention: Boolean = false,
    proceed: () -> Unit = {},
    allowBreak: Boolean = false,
    takeBreak: (Int) -> Unit = {}
) {
    val accent = if (intention) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val accentInk = featureContentColor(MaterialTheme.colorScheme, accent)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .36f)).padding(24.dp), contentAlignment = Alignment.Center) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp, shadowElevation = 0.dp, modifier = Modifier.widthIn(max = 336.dp).fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(color = accent, contentColor = accentInk, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (packageName != null) AppIcon(packageName, label, grayscale = !intention)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (intention) "Open $label?" else "$label paused", style = MaterialTheme.typography.headlineSmall)
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = accentInk.copy(alpha = .82f))
                        }
                    }
                }
                if (intention) {
                    var selected by remember { mutableStateOf<String?>(null) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Reply to someone", "Do something specific", "Just checking").forEach { choice ->
                            ChoicePill(choice, selected == choice, { selected = choice }, Modifier.fillMaxWidth())
                        }
                    }
                    Button(elevation = null, shapes = ButtonDefaults.shapes(), onClick = proceed, enabled = selected != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Continue with purpose") }
                }
                if (allowBreak) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 5).forEach { mins ->
                            ChoicePill("${mins}m break", false, { takeBreak(mins) }, Modifier.weight(1f))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = limits, modifier = Modifier.weight(1f)) { Text(manageLabel) }
                    Button(elevation = null, shapes = ButtonDefaults.shapes(), onClick = home) { Text("Go home") }
                }
            }
        }
    }
}
