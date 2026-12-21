package com.unscroll.app

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import com.unscroll.app.data.HabitStore
import com.unscroll.app.data.HabitSettings

/** Isolated preferences: never changes the user's choices, limits or accessibility access. */
class HabitSmokeTest : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments);start() }
    override fun onStart() {
        val result=Bundle()
        val name="habit-smoke-${System.nanoTime()}"
        val isolated=object : ContextWrapper(targetContext) {
            override fun getSharedPreferences(n: String,mode: Int)=super.getSharedPreferences(name,mode)
        }
        try {
            val tile=targetContext.packageManager.getServiceInfo(android.content.ComponentName(targetContext,com.unscroll.app.service.FocusTileService::class.java),0)
            check(tile.exported && tile.permission=="android.permission.BIND_QUICK_SETTINGS_TILE")
            var boot=1
            var now=1_000L
            val store=HabitStore(isolated,{boot},{now})
            check(store.settings.value==HabitSettings())
            check(!store.canBreak("social.app"))
            store.update(HabitSettings(apps=setOf("social.app"),breaks=true,pause=true,excluded=setOf("bank.app")))
            check(store.takeBreak("social.app",2))
            check(!store.takeBreak("social.app",5))
            check(store.breakUntil("social.app")==121_000L)
            val restored=HabitStore(isolated,{boot},{now})
            check(restored.settings.value.apps==setOf("social.app"))
            check(restored.settings.value.excluded==setOf("bank.app"))
            check(restored.breakUntil("social.app")==121_000L)
            now=121_000L
            check(restored.breakUntil("social.app")==null)
            check(!restored.canBreak("social.app"))
            now+=30*60_000L
            check(restored.canBreak("social.app"))
            check(restored.takeBreak("social.app",5))
            boot++
            now=0
            check(restored.breakUntil("social.app")==null)
            check(restored.canBreak("social.app"))
            restored.allowVisit("social.app")
            check(restored.allowedVisit("social.app"))
            restored.leave("social.app")
            check(!restored.allowedVisit("social.app"))
            restored.clear()
            check(restored.settings.value==HabitSettings())
            check(restored.breakUntil("social.app")==null)
            result.putString("stream","Passed: defaults, persisted settings and grants, duplicate break prevention, expiry, cooldown, reboot, visit lifecycle, reset and tile registration.")
            finish(Activity.RESULT_OK,result)
        } catch(error: Throwable) {
            result.putString("stream",error.stackTraceToString());finish(Activity.RESULT_CANCELED,result)
        } finally { targetContext.deleteSharedPreferences(name) }
    }
}
