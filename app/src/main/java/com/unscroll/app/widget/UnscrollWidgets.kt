package com.unscroll.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import com.unscroll.app.data.Preferences
import com.unscroll.app.MainActivity
import com.unscroll.app.R
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.domain.FocusClock
import com.unscroll.app.domain.UsageSnapshot
import com.unscroll.app.domain.durationLabel
import com.unscroll.app.ui.appColorScheme
import com.unscroll.app.ui.contrastingInk
import com.unscroll.app.ui.goalStatusLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class UsageWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context,manager: AppWidgetManager,ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context,manager: AppWidgetManager,id: Int,options: Bundle) = refresh(context)
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action==UnscrollWidgets.REFRESH) refresh(context) else super.onReceive(context,intent)
    }
    private fun refresh(context: Context) {
        val pending=goAsync()
        val app=context.applicationContext as UnscrollApplication
        app.scope.launch {
            try { withTimeout(8_000) { UnscrollWidgets.updateAll(app,refreshUsage=true) } }
            catch(_: TimeoutCancellationException) { UnscrollWidgets.usageError(app) }
            catch(cancel: CancellationException) { throw cancel }
            catch(_: Exception) { UnscrollWidgets.usageError(app) }
            finally { pending.finish() }
        }
    }
}

class FocusWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context,manager: AppWidgetManager,ids: IntArray) = update(context,null)
    override fun onAppWidgetOptionsChanged(context: Context,manager: AppWidgetManager,id: Int,options: Bundle) = update(context,null)
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action in UnscrollWidgets.focusActions) update(context,intent.action) else super.onReceive(context,intent)
    }
    private fun update(context: Context,action: String?) {
        val pending=goAsync()
        val app=context.applicationContext as UnscrollApplication
        app.scope.launch {
            try {
                withTimeout(8_000) {
                    app.focus.reconcile()
                    when(action) {
                        UnscrollWidgets.START_25 -> app.focus.start(25)
                        UnscrollWidgets.START_50 -> app.focus.start(50)
                        UnscrollWidgets.TOGGLE -> app.focus.toggle()
                        UnscrollWidgets.END -> app.focus.end()
                    }
                    UnscrollWidgets.updateFocus(app)
                }
            } catch(_: TimeoutCancellationException) { UnscrollWidgets.focusError(app) }
            catch(cancel: CancellationException) { throw cancel }
            catch(_: Exception) { UnscrollWidgets.focusError(app) }
            finally { pending.finish() }
        }
    }
}

internal data class FocusWidgetText(val value: String,val detail: String,val primary: String,val secondary: String)
internal fun focusWidgetText(clock: FocusClock,remaining: Long,endTime: String): FocusWidgetText = when {
    clock.remainingMs<=0 -> FocusWidgetText("Ready","Choose a quiet moment","Start 25 min","50 min")
    clock.running && remaining<=0 -> FocusWidgetText("Complete","Open your focus history","Focus again","50 min")
    clock.running -> FocusWidgetText("Focusing","Ends at $endTime","Pause","End")
    else -> FocusWidgetText("Paused","${if(remaining in 1..59_999) "<1m" else durationLabel(remaining)} remaining","Resume","End")
}

internal data class WidgetViews(val views: RemoteViews,val hasChart: Boolean=false,val usage: Boolean=false,val panelBackground: Int=R.drawable.widget_panel_light,val summary: Boolean=false,val rowCount: Int=0,val compactInk: Int=0,val panelInk: Int=0,val hasUpdated: Boolean=false)

object UnscrollWidgets {
    const val REFRESH="com.unscroll.app.widget.REFRESH"
    const val START_25="com.unscroll.app.widget.START_25"
    const val START_50="com.unscroll.app.widget.START_50"
    const val TOGGLE="com.unscroll.app.widget.TOGGLE"
    const val END="com.unscroll.app.widget.END"
    internal val focusActions=setOf(START_25,START_50,TOGGLE,END)
    private val time=DateTimeFormatter.ofPattern("HH:mm")

    private fun ids(context: Context,type: Class<out AppWidgetProvider>) =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context,type))

    suspend fun cacheUsage(app: UnscrollApplication,snapshot: UsageSnapshot,date: LocalDate) {
        val top=snapshot.apps.filter { it.durationMs>0 }.sortedByDescending { it.durationMs }.take(3)
        app.getSharedPreferences("widget_usage",Context.MODE_PRIVATE).edit().apply {
            putString("date",date.toString()); putBoolean("available",snapshot.available)
            putLong("total",snapshot.totalMs); putLong("updated",System.currentTimeMillis())
            putString("hourly",snapshot.hourly.joinToString(",")); putInt("top_count",top.size)
            repeat(3) { index ->
                val item=top.getOrNull(index)
                putString("top_${index}_package",item?.packageName)
                putString("top_${index}_label",item?.label)
                putLong("top_${index}_duration",item?.durationMs ?: 0)
            }
        }.apply()
        updateUsage(app)
        SummaryWidgets.update(app,true)
    }
    fun invalidateUsage(context: Context) { context.getSharedPreferences("widget_usage",Context.MODE_PRIVATE).edit().clear().apply() }

    suspend fun updateAll(app: UnscrollApplication,refreshUsage: Boolean) {
        if(ids(app,UsageWidget::class.java).isNotEmpty() || ids(app,TopAppsWidget::class.java).isNotEmpty()) {
            if(refreshUsage) {
                val date=LocalDate.now()
                cacheUsage(app,app.usage.read(date),date)
            } else { updateUsage(app); SummaryWidgets.update(app,true) }
        }
        updateFocus(app)
        SummaryWidgets.update(app,false)
    }

    internal fun isDark(app: UnscrollApplication,prefs: Preferences): Boolean = when(prefs.theme) {
        "dark" -> true; "light" -> false
        else -> app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK==Configuration.UI_MODE_NIGHT_YES
    }

    private fun base(app: UnscrollApplication,focus: Boolean,prefs: Preferences): RemoteViews {
        val dark=isDark(app,prefs)
        val colors=appColorScheme(app,prefs,dark)
        val views=RemoteViews(app.packageName,if(focus) R.layout.unscroll_focus_widget else R.layout.unscroll_widget)
        val background=if(focus) colors.secondaryContainer else colors.tertiaryContainer
        val ink=if(focus) colors.onSecondaryContainer else colors.onTertiaryContainer
        val statsInk=if(focus) ink else colors.onSurface
        val drawable=when {
            focus && dark -> R.drawable.widget_focus_dark
            focus -> R.drawable.widget_focus_light
            dark -> R.drawable.widget_usage_dark
            else -> R.drawable.widget_usage_light
        }
        views.setInt(R.id.widget_root,"setBackgroundResource",drawable)
        listOf(R.id.widget_title,R.id.widget_value,R.id.widget_detail).forEach { views.setTextColor(it,statsInk.toArgb()) }
        val art=widgetArtwork(app,focus,ink,colors.secondaryContainer)
        views.setImageViewBitmap(R.id.widget_art,art)
        if(focus) {
            views.setTextViewText(R.id.widget_title,"Make time\nto focus.")
            views.setInt(R.id.widget_primary,"setBackgroundResource",if(dark) R.drawable.widget_action_dark else R.drawable.widget_action_light)
            views.setTextColor(R.id.widget_primary_label,contrastingInk(ink).toArgb())
            views.setTextColor(R.id.widget_secondary,colors.onSurface.toArgb())
            views.setInt(R.id.widget_secondary,"setBackgroundResource",if(dark) R.drawable.widget_panel_dark else R.drawable.widget_panel_light)
            views.setImageViewBitmap(R.id.widget_primary_icon,widgetIcon(app,Icons.Rounded.PlayArrow,contrastingInk(ink)))
        } else {
            views.setTextViewText(R.id.widget_title,"Screen time")
            views.setTextColor(R.id.widget_updated,colors.onSurfaceVariant.toArgb())
            views.setImageViewBitmap(R.id.widget_compact_art,art)
            views.setTextColor(R.id.widget_hero_title,ink.toArgb())
            views.setTextColor(R.id.widget_hero_caption,ink.toArgb())
            views.setTextColor(R.id.widget_primary_label,ink.toArgb())
            views.setInt(R.id.widget_panel,"setBackgroundResource",if(dark) R.drawable.widget_panel_dark else R.drawable.widget_panel_light)
            views.setInt(R.id.widget_primary,"setBackgroundResource",if(dark) R.drawable.widget_usage_action_dark else R.drawable.widget_usage_action_light)
            views.setInt(R.id.widget_primary_icon,"setBackgroundResource",if(dark) R.drawable.widget_arrow_dark else R.drawable.widget_arrow_light)
            views.setImageViewBitmap(R.id.widget_primary_icon,widgetIcon(app,Icons.Rounded.NorthEast,contrastingInk(ink)))
            views.setImageViewBitmap(R.id.widget_refresh,widgetIcon(app,Icons.Rounded.Refresh,colors.onSurface))
            views.setImageViewBitmap(R.id.widget_secondary,widgetIcon(app,Icons.Rounded.Refresh,ink))
            listOf(R.id.widget_axis_start,R.id.widget_axis_middle,R.id.widget_axis_end).forEach { views.setTextColor(it,colors.onSurfaceVariant.toArgb()) }
        }
        if(Build.VERSION.SDK_INT>=31) {
            views.setColorStateList(R.id.widget_root,"setBackgroundTintList",ColorStateList.valueOf(background.toArgb()))
            if(focus) {
                views.setColorStateList(R.id.widget_primary,"setBackgroundTintList",ColorStateList.valueOf(ink.toArgb()))
                views.setColorStateList(R.id.widget_secondary,"setBackgroundTintList",ColorStateList.valueOf(colors.surfaceContainer.toArgb()))
            } else {
                views.setColorStateList(R.id.widget_panel,"setBackgroundTintList",ColorStateList.valueOf(colors.surfaceContainer.toArgb()))
                views.setInt(R.id.widget_primary,"setBackgroundResource",R.drawable.widget_panel_light)
                views.setColorStateList(R.id.widget_primary,"setBackgroundTintList",ColorStateList.valueOf(ink.copy(alpha=.1f).toArgb()))
                views.setColorStateList(R.id.widget_primary_icon,"setBackgroundTintList",ColorStateList.valueOf(ink.toArgb()))
            }
        }
        views.setOnClickPendingIntent(R.id.widget_root,open(app,if(focus) "Focus" else "Today"))
        return views
    }

    suspend fun updateUsage(app: UnscrollApplication) {
        val widgetIds=ids(app,UsageWidget::class.java)
        if(widgetIds.isEmpty()) return
        publish(app,widgetIds,usageViews(app))
    }

    internal suspend fun usageViews(app: UnscrollApplication,preferences: Preferences?=null): WidgetViews {
        val cache=app.getSharedPreferences("widget_usage",Context.MODE_PRIVATE)
        val available=app.usage.hasAccess()
        val fresh=available && cache.getBoolean("available",false) && cache.getString("date",null)==LocalDate.now().toString()
        val prefs=preferences ?: app.preferences.values.first()
        val views=base(app,false,prefs)
        views.setTextViewText(R.id.widget_value,if(fresh) durationLabel(cache.getLong("total",0)) else "—")
        views.setTextViewText(R.id.widget_detail,when {
            !available -> "Connect usage access"
            !fresh -> "Refresh to see today"
            else -> goalStatusLabel(prefs.goalMinutes*60_000L-cache.getLong("total",0))
        })
        val updated=cache.getLong("updated",0)
        views.setTextViewText(R.id.widget_updated,if(fresh) "Updated ${Instant.ofEpochMilli(updated).atZone(ZoneId.systemDefault()).format(time)}" else "")
        views.setTextViewText(R.id.widget_primary_label,if(available) "Insights" else "Connect")
        views.setOnClickPendingIntent(R.id.widget_primary,open(app,if(available) "Insights" else "Permission health"))
        views.setOnClickPendingIntent(R.id.widget_secondary,action(app,UsageWidget::class.java,REFRESH))
        views.setOnClickPendingIntent(R.id.widget_refresh,action(app,UsageWidget::class.java,REFRESH))
        val hourly=if(fresh) parseWidgetHours(cache.getString("hourly",null)) else null
        val hasChart=hourly?.any { it>0 }==true
        if(hasChart && hourly!=null) {
            val colors=appColorScheme(app,prefs,isDark(app,prefs))
            views.setImageViewBitmap(R.id.widget_chart,widgetChart(app,hourly,colors.tertiary.toArgb(),colors.tertiaryContainer.toArgb()))
        }
        val colors=appColorScheme(app,prefs,isDark(app,prefs))
        return WidgetViews(views,hasChart,usage=true,panelBackground=if(isDark(app,prefs)) R.drawable.widget_panel_dark else R.drawable.widget_panel_light,
            compactInk=colors.onTertiaryContainer.toArgb(),panelInk=colors.onSurface.toArgb(),hasUpdated=fresh)
    }

    suspend fun updateFocus(app: UnscrollApplication) {
        val widgetIds=ids(app,FocusWidget::class.java)
        if(widgetIds.isEmpty()) return
        publish(app,widgetIds,focusViews(app))
    }

    internal suspend fun focusViews(app: UnscrollApplication,preferences: Preferences?=null): WidgetViews {
        val clock=app.preferences.focus.first()
        val remaining=clock.remaining(SystemClock.elapsedRealtime(),app.boot)
        val ending=Instant.ofEpochMilli(System.currentTimeMillis()+remaining).atZone(ZoneId.systemDefault()).format(time)
        val text=focusWidgetText(clock,remaining,ending)
        val prefs=preferences ?: app.preferences.values.first()
        val views=base(app,true,prefs)
        views.setTextViewText(R.id.widget_value,text.value)
        views.setTextViewText(R.id.widget_detail,text.detail)
        views.setTextViewText(R.id.widget_primary_label,if(clock.remainingMs<=0 || remaining<=0) "25 min" else text.primary)
        views.setTextViewText(R.id.widget_secondary,text.secondary)
        val active=clock.remainingMs>0 && remaining>0
        val colors=appColorScheme(app,prefs,isDark(app,prefs))
        views.setImageViewBitmap(R.id.widget_primary_icon,widgetIcon(app,if(active && clock.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,contrastingInk(colors.onSecondaryContainer)))
        views.setContentDescription(R.id.widget_primary,if(active) "${text.primary} focus session" else "Start a 25 minute focus session")
        views.setContentDescription(R.id.widget_secondary,if(active) "End focus session" else "Start a 50 minute focus session")
        views.setOnClickPendingIntent(R.id.widget_primary,action(app,FocusWidget::class.java,if(active) TOGGLE else START_25))
        views.setOnClickPendingIntent(R.id.widget_secondary,action(app,FocusWidget::class.java,if(active) END else START_50))
        return WidgetViews(views)
    }

    suspend fun usageError(app: UnscrollApplication) {
        val content=usageViews(app)
        content.views.setTextViewText(R.id.widget_detail,"Open digixslop to retry")
        content.views.setTextViewText(R.id.widget_primary_label,"Open digixslop")
        content.views.setOnClickPendingIntent(R.id.widget_primary,open(app,"Today"))
        publish(app,ids(app,UsageWidget::class.java),content)
    }

    suspend fun focusError(app: UnscrollApplication) {
        val views=base(app,true,app.preferences.values.first())
        views.setTextViewText(R.id.widget_value,"Focus")
        views.setTextViewText(R.id.widget_detail,"Open digixslop to retry")
        views.setTextViewText(R.id.widget_primary_label,"Open timer")
        views.setViewVisibility(R.id.widget_secondary,View.GONE)
        views.setOnClickPendingIntent(R.id.widget_primary,open(app,"Focus"))
        AppWidgetManager.getInstance(app).updateAppWidget(ids(app,FocusWidget::class.java),views)
    }

    internal fun sizedViews(context: Context,content: WidgetViews,width: Int,height: Int): RemoteViews {
        val density=context.resources.displayMetrics.density
        val wide=width>=280 && height>=180
        val tall=width>=280 && height>=340
        return RemoteViews(content.views).apply {
            if(content.summary) {
                setViewVisibility(R.id.widget_summary_art,if(height>=320 && content.rowCount<3) View.VISIBLE else View.INVISIBLE)
                val visible=minOf(content.rowCount,if(height>=320) 3 else 2)
                listOf(R.id.widget_row_0,R.id.widget_row_1,R.id.widget_row_2).forEachIndexed { index,id ->
                    setViewVisibility(id,if(index<visible) View.VISIBLE else View.GONE)
                }
            } else if(content.usage) {
                listOf(R.id.widget_title,R.id.widget_value,R.id.widget_detail).forEach { id ->
                    setTextColor(id,if(tall) content.panelInk else content.compactInk)
                }
                setViewVisibility(R.id.widget_spacer,if(tall) View.GONE else View.VISIBLE)
                setViewVisibility(R.id.widget_hero,if(tall) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.widget_compact_art,if(tall) View.GONE else View.VISIBLE)
                setViewVisibility(R.id.widget_refresh,if(tall) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.widget_secondary,if(tall) View.GONE else View.VISIBLE)
                setViewVisibility(R.id.widget_updated,if(tall && content.hasUpdated) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.widget_chart_group,if(tall && height>=400 && content.hasChart) View.VISIBLE else View.GONE)
                setInt(R.id.widget_panel,"setBackgroundResource",if(tall) content.panelBackground else android.R.color.transparent)
                val inset=if(tall) (12*density).toInt() else 0
                setViewPadding(R.id.widget_panel,inset,inset,inset,inset)
                setTextViewTextSize(R.id.widget_value,TypedValue.COMPLEX_UNIT_SP,if(tall && height>=400) 30f else if(wide) 26f else 24f)
                setTextViewTextSize(R.id.widget_detail,TypedValue.COMPLEX_UNIT_SP,11f)
            } else {
                setTextViewTextSize(R.id.widget_title,TypedValue.COMPLEX_UNIT_SP,if(tall) 26f else if(wide) 18f else 14f)
                setTextViewTextSize(R.id.widget_value,TypedValue.COMPLEX_UNIT_SP,if(tall) 18f else if(wide) 14f else 12f)
                setTextViewTextSize(R.id.widget_detail,TypedValue.COMPLEX_UNIT_SP,if(tall) 12f else if(wide) 11f else 10f)
                if(Build.VERSION.SDK_INT>=31) {
                    setViewLayoutWidth(R.id.widget_art,if(tall) 96f else if(wide) 72f else 56f,TypedValue.COMPLEX_UNIT_DIP)
                    setViewLayoutHeight(R.id.widget_art,if(tall) 136f else if(wide) 100f else 80f,TypedValue.COMPLEX_UNIT_DIP)
                }
            }
        }
    }

    internal fun publish(app: UnscrollApplication,ids: IntArray,views: WidgetViews) {
        val manager=AppWidgetManager.getInstance(app)
        if(Build.VERSION.SDK_INT>=31) {
            val sizes=if(views.summary) listOf(220 to 260,280 to 280,280 to 340,320 to 400) else listOf(220 to 160,280 to 180,280 to 340,280 to 400,320 to 400)
            val responsive=RemoteViews(sizes.associate { (width,height) ->
                SizeF(width.toFloat(),height.toFloat()) to sizedViews(app,views,width,height)
            })
            manager.updateAppWidget(ids,responsive)
        } else ids.forEach { id ->
            val options=manager.getAppWidgetOptions(id)
            val landscape=app.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
            val width=options.getInt(if(landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,220)
            val height=options.getInt(if(landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,160)
            manager.updateAppWidget(id,sizedViews(app,views,width,height))
        }
    }

    internal fun open(context: Context,page: String): PendingIntent = PendingIntent.getActivity(context,page.hashCode(),
        Intent(context,MainActivity::class.java).putExtra(MainActivity.EXTRA_DESTINATION,page)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun action(context: Context,type: Class<out AppWidgetProvider>,action: String): PendingIntent =
        PendingIntent.getBroadcast(context,action.hashCode(),Intent(context,type).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
