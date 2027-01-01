package com.unscroll.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.unscroll.app.UnscrollApplication
import com.unscroll.app.domain.appCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

internal fun validateBackupPreferences(theme: String, goal: Int, retentionDays: Int, scheduleDays: Int, scheduleStart: Int, scheduleEnd: Int) {
    require(theme in setOf("system","light","dark"))
    require(goal in 30..480)
    require(retentionDays in setOf(0,90,180,365))
    require(scheduleDays in 1..127 && scheduleStart in 0..1439 && scheduleEnd in 0..1439 && scheduleStart!=scheduleEnd)
}

/** Versioned, local SAF backups. Validate the complete document before touching live data. */
class DataManager(private val context: Context,private val database: UnscrollDatabase,
    private val preferences: PreferenceStore,private val focus: FocusController,private val ruleStore: LimitStore?=null,private val habits: HabitStore?=null,private val changed: suspend () -> Unit = {}) {
    constructor(app: UnscrollApplication): this(app,app.database,app.preferences,app.focus,app.limits,app.habits,{
        com.unscroll.app.widget.UnscrollWidgets.invalidateUsage(app)
        try { com.unscroll.app.widget.UnscrollWidgets.updateAll(app,refreshUsage=false) }
        catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch(error: Exception) { android.util.Log.w("Unscroll","Widget update after data change failed",error) }
    })
    private val dao get()=database.dao()
    suspend fun export(uri: Uri,csv: Boolean) = withContext(Dispatchers.IO) {
        val text=if(csv) {
            fun escape(s: String)="\"${s.replace("\"","\"\"")}\""
            "date,package,label,duration_ms,estimated_openings\n"+dao.allUsage().joinToString("\n") { listOf(it.date,it.packageName,it.label,it.durationMs.toString(),it.openings.toString()).joinToString(",",transform=::escape) }
        } else {
            val p=preferences.values.first()
            JSONObject().put("version",2).put("exportedAt",System.currentTimeMillis())
                .put("preferences",JSONObject().put("theme",p.theme).put("dynamic",p.dynamic).put("black",p.trueBlack).put("goal",p.goalMinutes).put("focusApps",JSONArray(p.focusApps.toList())).put("limitReminders",p.limitReminders).put("focusReminder",p.focusReminder).put("retentionDays",p.retentionDays).put("focusScheduleEnabled",p.focusScheduleEnabled).put("focusScheduleDays",p.focusScheduleDays).put("focusScheduleStart",p.focusScheduleStart).put("focusScheduleEnd",p.focusScheduleEnd).put("categoryOverrides",JSONObject(p.categoryOverrides)))
                .put("usage",JSONArray().apply { dao.allUsage().forEach { put(JSONObject().put("date",it.date).put("package",it.packageName).put("label",it.label).put("duration",it.durationMs).put("openings",it.openings)) } })
                .put("limits",JSONArray().apply { dao.allLimits().forEach { put(JSONObject().put("package",it.packageName).put("label",it.label).put("minutes",it.minutes).put("enabled",it.enabled).put("mode",it.mode).put("members",it.members).put("days",it.days).put("startMinute",it.startMinute).put("endMinute",it.endMinute).put("usedMs",it.usedMs)) } })
                .put("focus",JSONArray().apply { dao.allFocus().forEach { put(JSONObject().put("endedAt",it.endedAt).put("duration",it.durationMs).put("label",it.label).put("completed",it.completed)) } }).toString(2)
        }
        val output=context.contentResolver.openOutputStream(uri,"wt") ?: error("Could not open the selected file")
        output.bufferedWriter().use { it.write(text) }
    }
    suspend fun restore(uri: Uri)=withContext(Dispatchers.IO) {
        val input=context.contentResolver.openInputStream(uri) ?: error("Could not open backup")
        val bytes=input.use { stream ->
            val output=java.io.ByteArrayOutputStream()
            val buffer=ByteArray(8192)
            while(output.size()<=10*1024*1024) {
                val count=stream.read(buffer)
                if(count<0) break
                output.write(buffer,0,count)
            }
            output.toByteArray()
        }
        require(bytes.size<=10*1024*1024) { "Backup exceeds 10 MB" }
        val root=JSONObject(bytes.toString(Charsets.UTF_8))
        val version=root.getInt("version")
        require(version in 1..2) { "Unsupported backup version" }
        fun text(o: JSONObject,key: String): String=o.getString(key).also { require(it.isNotBlank() && it.length<=512) { "Invalid $key" } }
        fun rows(key: String,max: Int): List<JSONObject> { val a=root.getJSONArray(key); require(a.length()<=max); return (0 until a.length()).map(a::getJSONObject) }
        val usage=rows("usage",100000).map { o ->
            val date=text(o,"date"); LocalDate.parse(date)
            val duration=o.getLong("duration"); val openings=o.getInt("openings")
            require(duration in 0..90_000_000 && openings in 0..1_000_000)
            DailyUsageEntity(date,text(o,"package"),text(o,"label"),duration,openings)
        }
        require(usage.distinctBy { it.date to it.packageName }.size==usage.size)
        val limits=rows("limits",1000).map { o ->
            var rule=LimitEntity(packageName=text(o,"package"),label=text(o,"label"),minutes=o.getInt("minutes"),enabled=o.getBoolean("enabled"))
            if(version==2) rule=rule.copy(mode=o.getString("mode"),members=o.getString("members"),days=o.getInt("days"),
                startMinute=o.getInt("startMinute"),endMinute=o.getInt("endMinute"),usedMs=o.getLong("usedMs"),checkpointAt=System.currentTimeMillis())
            rule.validate()
            require(context.packageName !in rule.packages())
            rule
        }
        val restoredFocus=rows("focus",100000).map { o -> val duration=o.getLong("duration"); val ended=o.getLong("endedAt"); require(duration in 0..86_400_000 && ended>0); FocusEntity(endedAt=ended,durationMs=duration,label=text(o,"label"),completed=o.getBoolean("completed")) }
        val p=root.getJSONObject("preferences")
        val theme=p.getString("theme")
        val goal=p.getInt("goal")
        val retentionDays=if(version==2 && p.has("retentionDays")) p.getInt("retentionDays") else 0
        val scheduleEnabled=version==2 && p.optBoolean("focusScheduleEnabled",false)
        val scheduleDays=if(version==2 && p.has("focusScheduleDays")) p.getInt("focusScheduleDays") else 31
        val scheduleStart=if(version==2 && p.has("focusScheduleStart")) p.getInt("focusScheduleStart") else 9*60
        val scheduleEnd=if(version==2 && p.has("focusScheduleEnd")) p.getInt("focusScheduleEnd") else 12*60
        validateBackupPreferences(theme,goal,retentionDays,scheduleDays,scheduleStart,scheduleEnd)
        val focusApps=if(version==2) p.getJSONArray("focusApps").let { a -> require(a.length()<=100); (0 until a.length()).map { a.getString(it).also { pkg -> require(validPackage(pkg) && pkg!=context.packageName) } }.toSet() } else emptySet()
        val categoryOverrides=if(version==2 && p.has("categoryOverrides")) {
            val obj=p.getJSONObject("categoryOverrides")
            buildMap {
                obj.keys().forEach { pkg ->
                    val cat=obj.getString(pkg)
                    require(validPackage(pkg) && cat in appCategories)
                    put(pkg,cat)
                }
            }
        } else emptyMap()
        val restoredPreferences=Preferences(true,p.getBoolean("dynamic"),theme,p.getBoolean("black"),goal,focusApps,
            if(version==2) p.getBoolean("limitReminders") else false,if(version==2) p.getBoolean("focusReminder") else false,
            retentionDays,scheduleEnabled,scheduleDays,scheduleStart,scheduleEnd,categoryOverrides)
        editData {
            // Stop any active timer before touching Room so a crash mid-restore never leaves stale focus running.
            preferences.saveFocus(com.unscroll.app.domain.FocusClock(0,0,-1,false))
            database.withTransaction {
                dao.clearUsage(); dao.clearHourly(); dao.clearLimits(); dao.clearFocus()
                dao.upsertUsage(usage); limits.forEach { dao.saveLimit(it) }; restoredFocus.forEach { dao.saveFocus(it) }
            }
            preferences.update(restoredPreferences)
        }
        changed()
    }
    suspend fun applyRetention(days: Int)=withContext(Dispatchers.IO) {
        require(days in setOf(0,90,180,365))
        if(days>0) editData {
            val cutoff=LocalDate.now().minusDays(days.toLong()).toString()
            dao.deleteBefore(cutoff)
            dao.deleteHourlyBefore(cutoff)
        }
        changed()
    }
    private suspend fun editData(action: suspend ()->Unit) {
        if(ruleStore!=null) ruleStore.editData { focus.editData(action) } else focus.editData(action)
    }
    suspend fun reset()=withContext(Dispatchers.IO) { editData { database.withTransaction { dao.clearUsage(); dao.clearHourly(); dao.clearLimits(); dao.clearFocus() }; preferences.clear(); habits?.clear() }; changed() }
    suspend fun deleteHistory()=withContext(Dispatchers.IO) { editData { database.withTransaction { dao.clearUsage(); dao.clearHourly(); dao.clearFocus() } }; changed() }
}
