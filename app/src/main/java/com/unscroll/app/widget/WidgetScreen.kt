@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.unscroll.app.ui.ContentPanel
import com.unscroll.app.ui.ScreenColumn
import com.unscroll.app.ui.cardButtonColors

private data class WidgetCardSpec(val title: String, val body: String, val button: String, val provider: Class<out AppWidgetProvider>)

@Composable internal fun WidgetScreen() {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    var manual by remember { mutableStateOf(false) }
    val cards = listOf(
        Triple(WidgetCardSpec("Daily usage", "Today’s screen time and goal progress.", "Add usage widget", UsageWidget::class.java), MaterialTheme.colorScheme.tertiaryContainer, 0),
        Triple(WidgetCardSpec("Focus time", "Start 25/50m sessions or pause without opening the app.", "Add focus widget", FocusWidget::class.java), MaterialTheme.colorScheme.secondaryContainer, 1),
        Triple(WidgetCardSpec("App limits", "Glance at allowances and blocking setup.", "Add limits widget", LimitsWidget::class.java), MaterialTheme.colorScheme.primaryContainer, 2),
        Triple(WidgetCardSpec("Top apps", "Most used apps today at a glance.", "Add top apps widget", TopAppsWidget::class.java), MaterialTheme.colorScheme.tertiaryContainer, 3)
    )
    ScreenColumn {
        Text("Widgets", style = MaterialTheme.typography.headlineMedium)
        cards.forEach { (spec, color, _) ->
            ContentPanel(color = color) {
                Text(spec.title, style = MaterialTheme.typography.titleLarge)
                Text(spec.body, style = MaterialTheme.typography.bodyMedium)
                Button(colors = cardButtonColors(), shapes = ButtonDefaults.shapes(), onClick = {
                    manual = !manager.isRequestPinAppWidgetSupported ||
                        !manager.requestPinAppWidget(ComponentName(context, spec.provider), null, null)
                }, elevation = null, modifier = Modifier.fillMaxWidth()) { Text(spec.button) }
            }
        }
        if (manual) Text("Long press your home screen, choose Widgets, then digixslop.", style = MaterialTheme.typography.bodyMedium)
        Text("Colors follow your app theme.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
