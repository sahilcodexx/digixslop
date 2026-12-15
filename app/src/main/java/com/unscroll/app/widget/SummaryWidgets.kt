package com.unscroll.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.ui.graphics.toArgb
import com.unscroll.app.R
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.data.Preferences
import com.unscroll.app.data.summary
import com.unscroll.app.domain.durationLabel
import com.unscroll.app.ui.IconCache
import com.unscroll.app.ui.appColorScheme
import com.unscroll.app.ui.contrastingInk
import com.unscroll.app.ui.featureContentColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.time.LocalDate

class TopAppsWidget : SummaryWidgetProvider(true)
class LimitsWidget : SummaryWidgetProvider(false)

open class SummaryWidgetProvider(private val topApps: Boolean) : AppWidgetProvider() {
    override fun onUpdate(context: Context,manager: AppWidgetManager,ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context,manager: AppWidgetManager,id: Int,options: Bundle) = refresh(context)
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action==UnscrollWidgets.REFRESH) refresh(context) else super.onReceive(context,intent)
    }
    private fun refresh(context: Context) {
        val pending=goAsync()
        val app=context.applicationContext as UnscrollApplication
        app.scope.launch {
            try {
                withTimeout(8_000) {
                    if(topApps) UnscrollWidgets.updateAll(app,true) else SummaryWidgets.update(app,false)
                }
            } catch(_: TimeoutCancellationException) { SummaryWidgets.update(app,topApps,error=true) }
            catch(cancel: CancellationException) { throw cancel }
            catch(_: Exception) { SummaryWidgets.update(app,topApps,error=true) }
            finally { pending.finish() }
        }
    }
}

internal data class LimitsWidgetState(val status: String,val action: String,val page: String)
internal fun limitsWidgetState(count: Int,enabled: Int,usage: Boolean,blocking: Boolean): LimitsWidgetState = when {
    count==0 -> LimitsWidgetState("No limits yet","Add a limit","Limits")
    !usage -> LimitsWidgetState("Usage access off","Connect","Permission health")
    !blocking -> LimitsWidgetState("Blocking access off","Set up limits","Limits")
    enabled==0 -> LimitsWidgetState("All limits paused","Manage limits","Limits")
    else -> LimitsWidgetState("$enabled enabled","Manage limits","Limits")
}

internal object SummaryWidgets {
    private fun type(topApps: Boolean)=if(topApps) TopAppsWidget::class.java else LimitsWidget::class.java
    suspend fun update(app: UnscrollApplication,topApps: Boolean,error: Boolean=false) {
        val ids=AppWidgetManager.getInstance(app).getAppWidgetIds(ComponentName(app,type(topApps)))
        if(ids.isEmpty()) return
        UnscrollWidgets.publish(app,ids,views(app,topApps,error=error))
    }

    internal suspend fun views(app: UnscrollApplication,topApps: Boolean,preferences: Preferences?=null,error: Boolean=false): WidgetViews {
        val prefs=preferences ?: app.preferences.values.first()
        val dark=UnscrollWidgets.isDark(app,prefs)
        val colors=appColorScheme(app,prefs,dark)
        val background=if(topApps) colors.surfaceContainerHigh else colors.primaryContainer
        val ink=featureContentColor(colors,background)
        val views=RemoteViews(app.packageName,R.layout.unscroll_summary_widget)
        val labels=listOf(R.id.widget_row_label_0,R.id.widget_row_label_1,R.id.widget_row_label_2)
        val details=listOf(R.id.widget_row_detail_0,R.id.widget_row_detail_1,R.id.widget_row_detail_2)
        val icons=listOf(R.id.widget_row_icon_0,R.id.widget_row_icon_1,R.id.widget_row_icon_2)
        val rows=listOf(R.id.widget_row_0,R.id.widget_row_1,R.id.widget_row_2)
        var count=0
        var page=if(topApps) "All apps" else "Limits"
        var action=if(topApps) "All apps" else "Manage limits"
        var empty=""
        var status=""
        fun row(index: Int,pkg: String,label: String,detail: String) {
            views.setTextViewText(labels[index],label)
            views.setTextViewText(details[index],detail)
            views.setTextColor(labels[index],colors.onSurface.toArgb())
            views.setTextColor(details[index],colors.onSurfaceVariant.toArgb())
            views.setImageViewBitmap(icons[index],IconCache.load(app,pkg) ?: widgetIcon(app,Icons.Rounded.Apps,colors.onSurface))
            views.setOnClickPendingIntent(rows[index],UnscrollWidgets.open(app,page))
        }
        if(topApps) {
            val cache=app.getSharedPreferences("widget_usage",Context.MODE_PRIVATE)
            val access=app.usage.hasAccess()
            val fresh=access && cache.getBoolean("available",false) && cache.contains("top_count") && cache.getString("date",null)==LocalDate.now().toString()
            status=if(fresh) "Updated "+java.time.Instant.ofEpochMilli(cache.getLong("updated",0)).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) else if(!access) "Usage access off" else "Refresh to see today"
            if(fresh) {
                count=cache.getInt("top_count",0).coerceIn(0,3)
                repeat(count) { i -> row(i,cache.getString("top_${i}_package","").orEmpty(),cache.getString("top_${i}_label","").orEmpty(),durationLabel(cache.getLong("top_${i}_duration",0))) }
            }
            empty=if(!access) "Connect to see your apps" else if(fresh) "No app time recorded today" else "Refresh your usage"
            if(!access) { page="Permission health"; action="Connect" }
        } else {
            val limits=app.database.dao().limits().first()
            val enabled=Settings.Secure.getString(app.contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val blocking=enabled.split(':').any { ComponentName.unflattenFromString(it)==ComponentName(app,com.unscroll.app.service.BlockingService::class.java) }
            val state=limitsWidgetState(limits.size,limits.count { it.enabled },app.usage.hasAccess() || limits.none { it.enabled && it.mode!="SCHEDULE" },blocking)
            page=state.page; action=state.action; status=state.status
            count=minOf(limits.size,3)
            limits.take(3).forEachIndexed { i,limit -> row(i,limit.packageName,limit.label,if(limit.enabled) limit.summary() else "Paused") }
            empty="Choose an app and daily allowance"
        }
        if(error) { status="Couldn’t refresh"; action="Open Unscroll"; page=if(topApps) "All apps" else "Limits" }
        views.setTextViewText(R.id.widget_value,if(topApps) "Top apps" else "App limits")
        views.setTextViewText(R.id.widget_detail,status)
        views.setTextViewText(R.id.widget_empty,empty)
        views.setViewVisibility(R.id.widget_empty,if(count==0) View.VISIBLE else View.GONE)
        views.setTextColor(R.id.widget_empty,if(count==0) ink.toArgb() else colors.onSurfaceVariant.toArgb())
        views.setImageViewBitmap(R.id.widget_summary_art,widgetArtwork(app,false,ink,colors.primaryContainer))
        views.setTextColor(R.id.widget_value,ink.toArgb())
        views.setTextColor(R.id.widget_detail,ink.toArgb())
        views.setTextViewText(R.id.widget_primary_label,action)
        views.setTextColor(R.id.widget_primary_label,ink.toArgb())
        views.setInt(R.id.widget_root,"setBackgroundResource",if(topApps) { if(dark) R.drawable.widget_top_apps_dark else R.drawable.widget_top_apps } else { if(dark) R.drawable.widget_limits_dark else R.drawable.widget_limits })
        views.setInt(R.id.widget_panel,"setBackgroundResource",if(dark) R.drawable.widget_panel_dark else R.drawable.widget_panel_light)
        if(count==0) {
            views.setInt(R.id.widget_panel,"setBackgroundResource",android.R.color.transparent)
            views.setViewPadding(R.id.widget_panel,0,0,0,0)
        }
        views.setImageViewBitmap(R.id.widget_primary_icon,widgetIcon(app,Icons.Rounded.NorthEast,contrastingInk(ink)))
        views.setImageViewBitmap(R.id.widget_secondary,widgetIcon(app,Icons.Rounded.Refresh,ink))
        if(Build.VERSION.SDK_INT>=31) {
            views.setColorStateList(R.id.widget_root,"setBackgroundTintList",ColorStateList.valueOf(background.toArgb()))
            if(count>0) views.setColorStateList(R.id.widget_panel,"setBackgroundTintList",ColorStateList.valueOf(colors.surfaceContainer.toArgb()))
            views.setColorStateList(R.id.widget_primary,"setBackgroundTintList",ColorStateList.valueOf(ink.copy(alpha=.1f).toArgb()))
            views.setColorStateList(R.id.widget_primary_icon,"setBackgroundTintList",ColorStateList.valueOf(ink.toArgb()))
        }
        views.setOnClickPendingIntent(R.id.widget_root,UnscrollWidgets.open(app,page))
        views.setOnClickPendingIntent(R.id.widget_primary,UnscrollWidgets.open(app,page))
        views.setOnClickPendingIntent(R.id.widget_secondary,android.app.PendingIntent.getBroadcast(app,if(topApps) 101 else 102,
            Intent(app,type(topApps)).setAction(UnscrollWidgets.REFRESH),android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE))
        return WidgetViews(views,summary=true,rowCount=count)
    }
}
