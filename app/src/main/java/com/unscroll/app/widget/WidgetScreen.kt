package com.unscroll.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.unscroll.app.ui.ContentPanel
import com.unscroll.app.ui.ScreenColumn

@Composable internal fun WidgetScreen() {
    val context=LocalContext.current
    val manager=remember(context) { AppWidgetManager.getInstance(context) }
    var manual by remember { mutableStateOf(false) }
    ScreenColumn {
        Text("A little help at a glance",style=MaterialTheme.typography.headlineMedium)
        ContentPanel(color=MaterialTheme.colorScheme.tertiaryContainer) {
            Text("Daily usage",style=MaterialTheme.typography.titleLarge)
            Text("Today’s screen time and remaining allowance, with a refresh action and a shortcut to Insights.")
            Button(onClick={
                manual=!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(ComponentName(context,UsageWidget::class.java),null,null)
            },elevation=null,modifier=Modifier.fillMaxWidth()) { Text("Add usage widget") }
        }
        ContentPanel(color=MaterialTheme.colorScheme.secondaryContainer) {
            Text("Focus time",style=MaterialTheme.typography.titleLarge)
            Text("Start a 25 or 50 minute session. Pause, resume or end it without opening the app. Tap the card for the live timer.")
            Button(onClick={
                manual=!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(ComponentName(context,FocusWidget::class.java),null,null)
            },elevation=null,modifier=Modifier.fillMaxWidth()) { Text("Add focus widget") }
        }
        if(manual) Text("Long press your home screen, choose Widgets, then Unscroll.",style=MaterialTheme.typography.bodyMedium)
        Text("Widgets follow your app colors. Android controls periodic usage updates; Refresh requests a fresh reading.",style=MaterialTheme.typography.bodySmall)
    }
}
