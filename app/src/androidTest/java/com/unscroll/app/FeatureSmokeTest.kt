package com.unscroll.app

import android.app.Activity
import android.app.Instrumentation
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.unscroll.app.data.*
import com.unscroll.app.domain.FocusClock
import com.unscroll.app.widget.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** Uses isolated Room/DataStore/files; does not modify the user's records, rules or timer. */
class FeatureSmokeTest : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val result=Bundle()
        try {
            runBlocking { verifyDataAndFocus(); verifyWidgetViews() }
            result.putString("stream","Passed: timer start/pause/resume/end/reboot/completion/retry; preferences; limit CRUD; JSON round trip and invalid restore; CSV escaping; history/reset isolation; four registered widgets; light/dark native RemoteViews, populated summary rows, compact statistics and footer placement.")
            finish(Activity.RESULT_OK,result)
        } catch(error: Throwable) {
            result.putString("stream",error.stackTraceToString())
            finish(Activity.RESULT_CANCELED,result)
        }
    }

    private suspend fun verifyDataAndFocus() {
        val directory=File(targetContext.cacheDir,"feature-test-${System.nanoTime()}").apply { mkdirs() }
        val storeScope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        val preferences=PreferenceStore(PreferenceDataStoreFactory.create(scope=storeScope,produceFile={File(directory,"test.preferences_pb")}))
        val database=Room.inMemoryDatabaseBuilder(targetContext,UnscrollDatabase::class.java).build()
        val dao=database.dao()
        var elapsed=10_000L
        var wall=1_800_000_000_000L
        var boot=1
        fun advance(ms: Long) { elapsed+=ms; wall+=ms }
        val timer=FocusController(preferences,dao,{elapsed},{boot},{wall})
        try {
            check(preferences.values.first()==Preferences())
            timer.start(5)
            timer.start(50)
            check(preferences.focus.first().totalMs==300_000L)
            timer.reconcile()
            check(dao.allFocus().isEmpty())
            advance(120_000)
            timer.toggle()
            check(!preferences.focus.first().running)
            check(preferences.focus.first().remainingMs==180_000L)
            advance(3_600_000)
            check(preferences.focus.first().remaining(elapsed,boot)==180_000L)
            timer.toggle()
            val finishing=preferences.focus.first()
            advance(180_001)
            timer.reconcile()
            check(preferences.focus.first().remainingMs==0L)
            check(dao.allFocus().single().durationMs==300_000L)
            timer.reconcile()
            // Recreate a process-death window after the history insert, before clearing preferences.
            preferences.saveFocus(finishing)
            timer.reconcile()
            check(dao.allFocus().size==1)
            check(preferences.focus.first().remainingMs==0L)
            timer.start(25)
            boot++
            elapsed=1_000
            timer.reconcile()
            check(!preferences.focus.first().running)
            check(preferences.focus.first().remainingMs==1_500_000L)
            timer.toggle()
            check(preferences.focus.first().bootId==boot && preferences.focus.first().running)
            timer.end()
            check(dao.allFocus().size==1)
            check(runCatching { timer.start(0) }.isFailure)
            check(preferences.focus.first().remainingMs==0L)

            preferences.update(Preferences(true,false,"dark",true,240))
            check(preferences.values.first().goalMinutes==240)
            dao.saveLimit(LimitEntity(packageName="test.reader",label="Reader",minutes=30))
            val rule=dao.allLimits().single()
            dao.saveLimit(rule.copy(minutes=45,enabled=false))
            check(dao.allLimits().single().minutes==45 && !dao.allLimits().single().enabled)
            dao.deleteLimit(rule.id)
            check(dao.allLimits().isEmpty())
            dao.saveLimit(rule.copy(minutes=45,enabled=false))
            val day=LocalDate.now().toString()
            dao.replaceDay(day,listOf(DailyUsageEntity(day,"test.reader","Reader, \"Calm\"",3_600_000L,7)))
            var changes=0
            val manager=DataManager(targetContext,database,preferences,timer) { changes++ }
            val json=File(directory,"backup.json")
            val csv=File(directory,"usage.csv")
            manager.export(Uri.fromFile(json),false)
            manager.export(Uri.fromFile(csv),true)
            check(csv.readText().contains("\"Reader, \"\"Calm\"\"\""))
            dao.clearUsage(); dao.clearLimits(); dao.clearFocus(); preferences.clear()
            manager.restore(Uri.fromFile(json))
            check(dao.allUsage().single().durationMs==3_600_000L)
            check(dao.allLimits().single().minutes==45 && !dao.allLimits().single().enabled)
            check(dao.allFocus().single().durationMs==300_000L)
            check(preferences.values.first()==Preferences(true,false,"dark",true,240))
            val beforeUsage=dao.allUsage()
            val beforeRules=dao.allLimits()
            val beforeHistory=dao.allFocus()
            val invalid=File(directory,"invalid.json")
            invalid.writeText(JSONObject(json.readText()).apply { getJSONObject("preferences").put("goal",9999) }.toString())
            check(runCatching { manager.restore(Uri.fromFile(invalid)) }.isFailure)
            check(dao.allUsage()==beforeUsage && dao.allLimits()==beforeRules && dao.allFocus()==beforeHistory)
            check(preferences.values.first().goalMinutes==240)
            invalid.writeText(JSONObject(json.readText()).apply { getJSONObject("preferences").remove("dynamic") }.toString())
            check(runCatching { manager.restore(Uri.fromFile(invalid)) }.isFailure)
            check(dao.allUsage()==beforeUsage && dao.allLimits()==beforeRules && dao.allFocus()==beforeHistory)
            manager.deleteHistory()
            check(dao.allUsage().isEmpty() && dao.allFocus().isEmpty())
            check(dao.allLimits().size==1 && preferences.values.first().goalMinutes==240)
            manager.reset()
            check(dao.allLimits().isEmpty() && preferences.values.first()==Preferences())
            check(changes==3)
        } finally {
            database.close()
            storeScope.coroutineContext[Job]!!.cancelAndJoin()
            directory.deleteRecursively()
        }
    }

    private suspend fun verifyWidgetViews() {
        val app=targetContext.applicationContext as UnscrollApplication
        val providers=AppWidgetManager.getInstance(app).installedProviders.filter { it.provider.packageName==app.packageName }
        check(providers.any { it.provider.className==UsageWidget::class.java.name })
        check(providers.any { it.provider.className==FocusWidget::class.java.name })
        check(providers.any { it.provider.className==TopAppsWidget::class.java.name })
        check(providers.any { it.provider.className==LimitsWidget::class.java.name })
        val prefs=app.preferences.values.first()
        val light=prefs.copy(theme="light",dynamic=false)
        val dark=prefs.copy(theme="dark",dynamic=false)
        val lightWidgets=listOf(UnscrollWidgets.usageViews(app,light),UnscrollWidgets.focusViews(app,light),SummaryWidgets.views(app,true,light),SummaryWidgets.views(app,false,light))
        val darkWidgets=listOf(UnscrollWidgets.usageViews(app,dark),UnscrollWidgets.focusViews(app,dark),SummaryWidgets.views(app,true,dark),SummaryWidgets.views(app,false,dark))
        val usage=UnscrollWidgets.usageViews(app)
        val focus=UnscrollWidgets.focusViews(app)
        var renderFailure: Throwable?=null
        runOnMainSync {
            try {
            val density=targetContext.resources.displayMetrics.density
            fun render(remote: WidgetViews,widthDp: Int,heightDp: Int): View {
                val view=UnscrollWidgets.sizedViews(targetContext,remote,widthDp,heightDp).apply(targetContext,FrameLayout(targetContext))
                view.measure(View.MeasureSpec.makeMeasureSpec((widthDp*density).toInt(),View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec((heightDp*density).toInt(),View.MeasureSpec.EXACTLY))
                view.layout(0,0,view.measuredWidth,view.measuredHeight)
                val value=view.findViewById<TextView>(R.id.widget_value)
                val detail=view.findViewById<TextView>(R.id.widget_detail)
                check(value.text.isNotBlank())
                check(value.layout.getLineWidth(0)<=value.width+1)
                val gap=detail.top+detail.baseline+detail.paint.fontMetrics.ascent-
                    (value.top+value.baseline+value.paint.fontMetrics.descent)
                if(!remote.summary) check(gap>=-2 && gap<=8*density+2) { "Related widget text separated by $gap pixels" }
                val action=view.findViewById<View>(R.id.widget_primary)
                val actionLabel=view.findViewById<TextView>(R.id.widget_primary_label)
                check(actionLabel.text.isNotBlank() && action.hasOnClickListeners())
                check(action.height>=48*density-1)
                val actions=action.parent as View
                check(kotlin.math.abs(actions.bottom-(view.height-view.paddingBottom))<=2) { "Widget actions overflow at ${widthDp}x$heightDp: bottom=${actions.bottom}, expected=${view.height-view.paddingBottom}" }
                if(remote.usage && heightDp>=340 && widthDp>=280) {
                    val panel=view.findViewById<View>(R.id.widget_panel)
                    val chart=view.findViewById<View>(R.id.widget_chart_group)
                    val statsHeight=panel.height-panel.paddingTop-panel.paddingBottom
                    val stats=view.findViewById<View>(R.id.widget_value).parent as View
                    val last=if(chart.visibility==View.VISIBLE) chart else detail
                    val expected=maxOf(last.bottom.toFloat(),48*density)
                    check(stats.height==last.bottom) { "Statistics column stretches past its content" }
                    check(kotlin.math.abs(statsHeight-expected)<=4*density) { "Statistics panel contains empty height: $statsHeight vs $expected" }
                }
                return view
            }
            listOf(usage,focus).forEach { remote ->
                listOf(220 to 160,340 to 180,314 to 360,360 to 400).forEach { (width,height) -> render(remote,width,height) }
            }
            val fullDay=usage.copy(views=android.widget.RemoteViews(usage.views),hasChart=true)
            fullDay.views.setTextViewText(R.id.widget_value,"23h 59m")
            listOf(220 to 160,340 to 180,314 to 360,360 to 400).forEach { (w,h) -> render(fullDay,w,h) }
            listOf(lightWidgets,darkWidgets).forEach { widgets ->
                widgets.forEach { remote ->
                    val sizes=if(remote.summary) listOf(220 to 260,280 to 280,314 to 320,314 to 360,360 to 400) else listOf(220 to 160,340 to 180,314 to 360,360 to 400)
                    sizes.forEach { (w,h) -> render(remote,w,h) }
                }
                widgets.filter { it.summary }.forEach { remote ->
                    val fixture=remote.copy(views=android.widget.RemoteViews(remote.views),rowCount=3)
                    fixture.views.setViewVisibility(R.id.widget_empty,View.GONE)
                    listOf(R.id.widget_row_label_0,R.id.widget_row_label_1,R.id.widget_row_label_2).forEach { fixture.views.setTextViewText(it,"A long app name for layout checks") }
                    listOf(R.id.widget_row_detail_0,R.id.widget_row_detail_1,R.id.widget_row_detail_2).forEach { fixture.views.setTextViewText(it,"23h 59m daily") }
                    listOf(220 to 260,314 to 320,314 to 360).forEach { (w,h) -> render(fixture,w,h) }
                }
            }
            fun preview(widthDp: Int,heightDp: Int,file: String) {
                val width=(widthDp*density).toInt()
                val height=(heightDp*density).toInt()
                val gap=(12*density).toInt()
                val bitmap=Bitmap.createBitmap(width+gap*2,height*2+gap*3,Bitmap.Config.ARGB_8888)
                val canvas=Canvas(bitmap).apply { drawColor(android.graphics.Color.rgb(238,242,244)) }
                listOf(usage,focus).forEachIndexed { index,remote ->
                    val view=render(remote,widthDp,heightDp)
                    canvas.save()
                    canvas.translate(gap.toFloat(),(gap+index*(height+gap)).toFloat())
                    view.draw(canvas)
                    canvas.restore()
                }
                File(targetContext.cacheDir,file).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                bitmap.recycle()
            }
            val cellWidth=(314*density).toInt()
            val cellHeight=(360*density).toInt()
            val gutter=(12*density).toInt()
            val grid=Bitmap.createBitmap(cellWidth*2+gutter*3,cellHeight*4+gutter*5,Bitmap.Config.ARGB_8888)
            val gridCanvas=Canvas(grid).apply { drawColor(android.graphics.Color.rgb(238,242,244)) }
            listOf(lightWidgets,darkWidgets).forEachIndexed { column,widgets ->
                widgets.forEachIndexed { row,remote ->
                    gridCanvas.save()
                    gridCanvas.translate((gutter+column*(cellWidth+gutter)).toFloat(),(gutter+row*(cellHeight+gutter)).toFloat())
                    render(remote,314,360).draw(gridCanvas)
                    gridCanvas.restore()
                }
            }
            File(targetContext.cacheDir,"widgets-theme-preview.png").outputStream().use { grid.compress(Bitmap.CompressFormat.PNG,100,it) }
            grid.recycle()
            preview(340,180,"widgets-preview.png")
            preview(314,360,"widgets-tall-preview.png")
            } catch(error: Throwable) { renderFailure=error }
        }
        renderFailure?.let { throw it }
    }
}
