package com.unscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable internal fun BlockedScreen(label: String,reason: String,home: ()->Unit,limits: ()->Unit,
    manageLabel: String="Manage limits",packageName: String?=null,intention: Boolean=false,proceed: ()->Unit={},allowBreak: Boolean=false,takeBreak: (Int)->Unit={}) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.32f)).padding(24.dp),contentAlignment=Alignment.Center) {
        Surface(shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.surfaceContainer,
            modifier=Modifier.widthIn(max=320.dp).fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    if(packageName!=null) AppIcon(packageName,label,grayscale=true)
                    Text(if(intention) "Open $label?" else "$label is locked",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                }
                Text(reason,style=MaterialTheme.typography.bodyLarge)
                if(intention) {
                    var reason by remember { mutableStateOf<String?>(null) }
                    listOf("Reply to someone","Do something specific","Just checking").forEach { choice ->
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            RadioButton(selected=reason==choice,onClick={reason=choice})
                            TextButton(onClick={reason=choice}) { Text(choice) }
                        }
                    }
                    Button(onClick=proceed,enabled=reason!=null,modifier=Modifier.fillMaxWidth()) { Text("Continue with purpose") }
                }
                if(allowBreak) {
                    Text("A short break, then your restriction returns.",style=MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={takeBreak(2)},modifier=Modifier.weight(1f)) { Text("2 minutes") }
                        OutlinedButton(onClick={takeBreak(5)},modifier=Modifier.weight(1f)) { Text("5 minutes") }
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.End),verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick=limits) { Text(manageLabel) }
                    Button(onClick=home) { Text("Go home") }
                }
            }
        }
    }
}
