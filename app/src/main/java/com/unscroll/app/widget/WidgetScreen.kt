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
import com.unscroll.app.ui.cardButtonColors

@Composable internal fun WidgetScreen() {
    val context=LocalContext.current
    val manager=remember(context) { AppWidgetManager.getInstance(context) }
    var manual by remember { mutableStateOf(false) }
    ScreenColumn {
        Text("A little help at a glance",style=MaterialTheme.typography.headlineMedium)
        ContentPanel(color=MaterialTheme.colorScheme.tertiaryContainer) {
            Text("Daily usage",style=MaterialTheme.typography.titleLarge)
            Text("Today’s screen time and remaining allowance, with a refresh action and a shortcut to Insights.")
            Button(colors=cardButtonColors(),onClick={
                manual=!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(ComponentName(context,UsageWidget::class.java),null,null)
            },elevation=null,modifier=Modifier.fillMaxWidth()) { Text("Add usage widget") }
        }
        ContentPanel(color=MaterialTheme.colorScheme.secondaryContainer) {
            Text("Focus time",style=MaterialTheme.typography.titleLarge)
            Text("Start a 25 or 50 minute session. Pause, resume or end it without opening the app. Uses the app selection saved in Focus. Tap the card for the live timer.")
            Button(colors=cardButtonColors(),onClick={
                manual=!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(ComponentName(context,FocusWidget::class.java),null,null)
            },elevation=null,modifier=Modifier.fillMaxWidth()) { Text("Add focus widget") }
        }
        ContentPanel(color=MaterialTheme.colorScheme.primaryContainer) {
            Text("App limits",style=MaterialTheme.typography.titleLarge)
            Text("Check daily allowances and blocking setup. Tap to manage your limits.")
            Button(colors=cardButtonColors(),onClick={
                manual=!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(ComponentName(context,LimitsWidget::class.java),null,null)
            },elevation=null,modifier=Modifier.fillMaxWidth()) { Text("Add limits widget") }
        }
        ContentPanel(color=MaterialTheme.colorScheme.tertiaryContainer) {
            Text("Top apps",style=MaterialTheme.typography.titleLarge)
            Text("Your most used apps today, with a shortcut to the full list.")
            Button(colors=cardButtonColors(),onClick={
                manual=!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(ComponentName(context,TopAppsWidget::class.java),null,null)
            },elevation=null,modifier=Modifier.fillMaxWidth()) { Text("Add top apps widget") }
        }
        if(manual) Text("Long press your home screen, choose Widgets, then digixslop.",style=MaterialTheme.typography.bodyMedium)
        Text("Widgets follow your app colors. Android controls periodic usage updates; Refresh requests a fresh reading.",style=MaterialTheme.typography.bodySmall)
    }
}
