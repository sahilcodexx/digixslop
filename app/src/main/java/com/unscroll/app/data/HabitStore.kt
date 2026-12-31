package com.unscroll.app.data

import android.content.Context
import android.os.SystemClock
import com.unscroll.app.domain.BreakGrant
import com.unscroll.app.domain.bedtimeActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZonedDateTime

data class HabitSettings(
    val apps: Set<String> = emptySet(), val pause: Boolean = false,
    val breaks: Boolean = false, val cooldownMinutes: Int = 30,
    val bedtime: Boolean = false, val start: Int = 22 * 60, val end: Int = 7 * 60,
    val reminders: Boolean = false, val safePayments: Boolean = true, val excluded: Set<String> = emptySet()
) {
    fun asleep(now: ZonedDateTime) = bedtime && bedtimeActive(now.hour * 60 + now.minute, start, end)
}

/** Device-local choices and temporary grants, never imported through usage backups. */
class HabitStore(context: Context, private val boot: () -> Int, private val elapsed: () -> Long = SystemClock::elapsedRealtime) {
    private val disk = context.getSharedPreferences("habits", Context.MODE_PRIVATE)
    private fun read() = HabitSettings(disk.getStringSet("apps", emptySet())!!.toSet(),disk.getBoolean("pause",false),
        disk.getBoolean("breaks",false),disk.getInt("cooldown",30),disk.getBoolean("bedtime",false),
        disk.getInt("start",1320),disk.getInt("end",420),disk.getBoolean("reminders",false),
        disk.getBoolean("safePayments",true),disk.getStringSet("excluded",emptySet())!!.toSet())
    private val changes = MutableStateFlow(read())
    val settings = changes.asStateFlow()
    private val revision = MutableStateFlow(0L)
    val events = revision.asStateFlow()
    private fun pruneExpired(editor: android.content.SharedPreferences.Editor, now: Long, currentBoot: Int) {
        disk.all.keys.filter { it.startsWith("until_") }.forEach { key ->
            val pkg=key.removePrefix("until_")
            val value=grant(pkg)
            if(!value.active(now,currentBoot) && value.eligible(now,currentBoot)) {
                editor.remove("boot_$pkg").remove("until_$pkg").remove("next_$pkg")
            }
        }
    }
    @Synchronized fun update(value: HabitSettings) {
        require(value.start in 0..1439 && value.end in 0..1439 && value.start != value.end)
        require(value.cooldownMinutes in setOf(15,30,60))
        val editor=disk.edit().putStringSet("apps",value.apps).putBoolean("pause",value.pause).putBoolean("breaks",value.breaks)
            .putInt("cooldown",value.cooldownMinutes).putBoolean("bedtime",value.bedtime).putInt("start",value.start)
            .putInt("end",value.end).putBoolean("reminders",value.reminders).putBoolean("safePayments",value.safePayments)
            .putStringSet("excluded",value.excluded)
        pruneExpired(editor,elapsed(),boot())
        editor.apply()
        changes.value = value
        revision.value++
    }
    private fun grant(pkg: String) = BreakGrant(disk.getInt("boot_$pkg",-1),disk.getLong("until_$pkg",0),disk.getLong("next_$pkg",0))
    fun breakUntil(pkg: String): Long? = grant(pkg).takeIf { settings.value.breaks && it.active(elapsed(),boot()) }?.expires
    fun canBreak(pkg: String) = settings.value.breaks && grant(pkg).eligible(elapsed(),boot())
    @Synchronized fun takeBreak(pkg: String, minutes: Int): Boolean {
        require(validPackage(pkg) && minutes in setOf(2,5))
        if(!canBreak(pkg)) return false
        val end = elapsed() + minutes * 60_000L
        disk.edit().putInt("boot_$pkg",boot()).putLong("until_$pkg",end)
            .putLong("next_$pkg",end + settings.value.cooldownMinutes * 60_000L).apply()
        revision.value++
        return true
    }
    fun nextBreakExpiry(): Long? = if(!settings.value.breaks) null else disk.all.keys
        .filter { it.startsWith("until_") }.mapNotNull { breakUntil(it.removePrefix("until_")) }.minOrNull()
    @Synchronized fun notifyExpiry() {
        disk.edit().also { pruneExpired(it,elapsed(),boot()) }.apply()
        revision.value++
    }
    @Synchronized fun clear() {
        disk.edit().clear().apply()
        visits.clear()
        changes.value=HabitSettings()
        revision.value++
    }
    private val visits = mutableSetOf<String>()
    @Synchronized fun allowedVisit(pkg: String) = pkg in visits
    @Synchronized fun allowVisit(pkg: String) { visits.add(pkg); revision.value++ }
    @Synchronized fun leave(pkg: String?) { visits.clear() }
}
