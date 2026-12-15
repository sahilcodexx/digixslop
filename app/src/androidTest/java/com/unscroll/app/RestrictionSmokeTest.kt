package com.unscroll.app

import android.app.Activity
import android.app.Instrumentation
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Bundle
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.unscroll.app.data.*
import com.unscroll.app.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File

/** Only temporary databases/preferences/files are mutated; no real rules, timer or permissions. */
class RestrictionSmokeTest : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val result=Bundle()
        try {
            runBlocking { verifyMigration(); verifyRulesAndBackups() }
            result.putString("stream","Passed: non-destructive v1 migration; persistent counters across midnight/recreation/edits/pause; shared accounting; v2 backup and v1 restore; invalid restore preservation; once-only focus completion callback.")
            finish(Activity.RESULT_OK,result)
        } catch(error: Throwable) {
            result.putString("stream",error.stackTraceToString()); finish(Activity.RESULT_CANCELED,result)
        }
    }
    private suspend fun verifyMigration() {
        val name="migration-test-${System.nanoTime()}.db"
        val path=targetContext.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path,null).use { db ->
            db.execSQL("CREATE TABLE daily_usage (date TEXT NOT NULL,packageName TEXT NOT NULL,label TEXT NOT NULL,durationMs INTEGER NOT NULL,openings INTEGER NOT NULL,PRIMARY KEY(date,packageName))")
            db.execSQL("CREATE TABLE blocking_rules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,packageName TEXT NOT NULL,label TEXT NOT NULL,minutes INTEGER NOT NULL,enabled INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE focus_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,endedAt INTEGER NOT NULL,durationMs INTEGER NOT NULL,label TEXT NOT NULL,completed INTEGER NOT NULL)")
            db.execSQL("INSERT INTO blocking_rules VALUES(1,'test.reader','Reader',45,0)")
            db.execSQL("INSERT INTO daily_usage VALUES('2026-12-01','test.reader','Reader',60000,2)")
            db.version=1
        }
        val database=Room.databaseBuilder(targetContext,UnscrollDatabase::class.java,name).addMigrations(RULE_MIGRATION).build()
        try {
            val rule=database.dao().allLimits().single()
            check(rule.minutes==45 && !rule.enabled && rule.mode=="DAILY" && rule.usedMs==0L)
            check(database.dao().allUsage().single().durationMs==60_000L)
        } finally { database.close(); targetContext.deleteDatabase(name) }
    }
    private suspend fun verifyRulesAndBackups() {
        val directory=File(targetContext.cacheDir,"restrictions-${System.nanoTime()}").apply { mkdirs() }
        val storeScope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        val preferences=PreferenceStore(PreferenceDataStoreFactory.create(scope=storeScope,produceFile={File(directory,"prefs.preferences_pb")}))
        val database=Room.inMemoryDatabaseBuilder(targetContext,UnscrollDatabase::class.java).build()
        val dao=database.dao()
        var time=1_800_000_000_000L
        var notifications=0
        val read: suspend (Long,Long)->UsageSnapshot={ from,to -> UsageSnapshot(apps=listOf(AppUsage("test.social","Social",(to-from)/2,1),AppUsage("test.video","Video",(to-from)-(to-from)/2,1)),available=true,historyAvailable=true) }
        var rules=LimitStore(dao,read,{time})
        val timer=FocusController(preferences,dao,{time},{1},{time},{notifications++})
        try {
            rules.save(LimitEntity(packageName="test.social",label="Shared",minutes=30,mode="PERSISTENT",members="test.video"))
            time+=1_800_000L
            val exhausted=rules.checkpoint().single()
            check(exhausted.usedMs==1_800_000L)
            time+=86_400_000L
            rules=LimitStore(dao,read,{time})
            check(rules.checkpoint().single().usedMs==1_800_000L)
            rules.save(exhausted.copy(minutes=45))
            time+=900_000L
            check(rules.checkpoint().single().usedMs==2_700_000L)
            rules.save(dao.allLimits().single().copy(enabled=false))
            time+=86_400_000L
            rules.save(dao.allLimits().single().copy(enabled=true,minutes=60))
            check(dao.allLimits().single().usedMs==2_700_000L)
            time+=900_000L
            check(rules.checkpoint().single().usedMs==3_600_000L)
            rules.save(dao.allLimits().single().copy(label="New name"))
            check(dao.allLimits().single().usedMs==3_600_000L)
            rules.save(LimitEntity(packageName="test.reader",label="Bedtime",minutes=30,mode="SCHEDULE",days=31,startMinute=1320,endMinute=420))
            preferences.update(Preferences(onboarded=true,theme="dark",focusApps=setOf("test.social"),limitReminders=true,focusReminder=true))
            timer.start(5)
            val finishing=preferences.focus.first()
            time+=300_001
            timer.reconcile()
            check(notifications==1)
            preferences.saveFocus(finishing); timer.reconcile()
            check(notifications==1 && dao.allFocus().size==1)
            rules.save(dao.allLimits().first { it.mode=="PERSISTENT" }.copy(minutes=120))
            rules.setBlockedPackage("test.social")
            time+=600_000L
            check(rules.checkpoint().first { it.mode=="PERSISTENT" }.usedMs==3_900_000L)
            rules.setBlockedPackage(null)
            val counter=dao.allLimits().first { it.mode=="PERSISTENT" }.usedMs
            time-=60_000L
            check(rules.checkpoint().first { it.mode=="PERSISTENT" }.usedMs==counter)
            time+=60_000L
            check(rules.checkpoint().first { it.mode=="PERSISTENT" }.usedMs==counter+60_000L)
            val expectedUsed=counter+60_000L
            val manager=DataManager(targetContext,database,preferences,timer,rules)
            val backup=File(directory,"backup.json")
            manager.export(Uri.fromFile(backup),false)
            manager.reset()
            manager.restore(Uri.fromFile(backup))
            check(dao.allLimits().map { it.mode }.toSet()==setOf("PERSISTENT","SCHEDULE"))
            check(dao.allLimits().single { it.mode=="PERSISTENT" }.usedMs==expectedUsed)
            check(preferences.values.first().focusApps==setOf("test.social") && preferences.values.first().focusReminder)
            val before=dao.allLimits()
            val invalid=File(directory,"invalid.json")
            invalid.writeText(JSONObject(backup.readText()).apply { getJSONArray("limits").getJSONObject(0).put("mode","unsupported") }.toString())
            check(runCatching { manager.restore(Uri.fromFile(invalid)) }.isFailure)
            check(dao.allLimits()==before)
            manager.deleteHistory()
            check(dao.allLimits().single { it.mode=="PERSISTENT" }.usedMs==expectedUsed)
            val legacy=File(directory,"v1.json")
            legacy.writeText(JSONObject(backup.readText()).put("version",1).toString())
            manager.restore(Uri.fromFile(legacy))
            check(dao.allLimits().all { it.mode=="DAILY" && it.usedMs==0L })
            check(preferences.values.first().focusApps.isEmpty() && !preferences.values.first().focusReminder)
        } finally {
            database.close(); storeScope.coroutineContext[Job]!!.cancelAndJoin(); directory.deleteRecursively()
        }
    }
}
