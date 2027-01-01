package com.unscroll.app.data

import com.unscroll.app.domain.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*

val limitModes=listOf("DAILY","PERSISTENT","SCHEDULE","OPENINGS")
fun LimitEntity.packages(): Set<String> = (members.split(',').filter(String::isNotBlank)+packageName).toSet()
fun validPackage(value: String)=value.length in 1..255 && value.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*"))
fun LimitEntity.validate() {
    require(id>=0 && label.isNotBlank() && label.length<=512 && minutes in 1..1440)
    require(mode in limitModes && packages().size<=100 && packages().all(::validPackage))
    require(days in 1..127 && startMinute in 0..1439 && endMinute in 0..1439)
    require(mode!="SCHEDULE" || startMinute!=endMinute)
    require(usedMs>=0 && checkpointAt>=0)
}
fun LimitEntity.schedule()=Schedule(daysMaskToSet(days),LocalTime.of(startMinute/60,startMinute%60),LocalTime.of(endMinute/60,endMinute%60))
fun focusScheduleRule(preferences: Preferences): Rule? {
    if(!preferences.focusScheduleEnabled || preferences.focusApps.isEmpty() || preferences.focusScheduleDays !in 1..127 ||
        preferences.focusScheduleStart !in 0..1439 || preferences.focusScheduleEnd !in 0..1439 ||
        preferences.focusScheduleStart==preferences.focusScheduleEnd) return null
    val schedule=Schedule(daysMaskToSet(preferences.focusScheduleDays),
        LocalTime.of(preferences.focusScheduleStart/60,preferences.focusScheduleStart%60),
        LocalTime.of(preferences.focusScheduleEnd/60,preferences.focusScheduleEnd%60))
    return Rule(Long.MIN_VALUE+1,preferences.focusApps,RuleType.SCHEDULE,enabled=true,schedule=schedule)
}
fun LimitEntity.toRule()=Rule(id,packages(),when(mode) { "PERSISTENT" -> RuleType.PERSISTENT; "SCHEDULE" -> RuleType.SCHEDULE; "OPENINGS" -> RuleType.OPENINGS; else -> RuleType.DAILY_TIME },if(mode=="OPENINGS") minutes.toLong() else minutes*60_000L,enabled,if(mode=="SCHEDULE") schedule() else null)
fun LimitEntity.summary(): String = when(mode) {
    "SCHEDULE" -> "%02d:%02d–%02d:%02d".format(startMinute/60,startMinute%60,endMinute/60,endMinute%60)
    "OPENINGS" -> "$minutes opens daily"
    "PERSISTENT" -> when {
        usedMs>=minutes*60_000L -> "Locked until changed"
        minutes*60_000L-usedMs<60_000 -> "<1m remaining"
        else -> "${durationLabel(minutes*60_000L-usedMs)} remaining"
    }
    else -> "${durationLabel(minutes*60_000L)} ${if(packages().size>1) "shared daily" else "daily"}"
}
fun reminderLead(total: Long)=minOf(300_000L,total/5)

/** Checkpoints survive process death and midnight; configuration edits never reset a running counter. */
class LimitStore(private val dao: UnscrollDao,private val read: suspend (Long,Long)->UsageSnapshot,private val now: ()->Long=System::currentTimeMillis) {
    private val mutex=Mutex()
    private var blockedPackage: String?=null
    suspend fun setBlockedPackage(value: String?)=mutex.withLock {
        if(value!=blockedPackage) { checkpointLocked(); blockedPackage=value }
    }
    internal suspend fun editData(action: suspend ()->Unit)=mutex.withLock { action() }
    suspend fun checkpoint(): List<LimitEntity> = mutex.withLock { checkpointLocked() }
    private suspend fun checkpointLocked(): List<LimitEntity> {
        val end=now()
        val snapshots=mutableMapOf<Long,UsageSnapshot>()
        return dao.allLimits().map { rule ->
            if(rule.mode!="PERSISTENT" || !rule.enabled || rule.usedMs>=rule.minutes*60_000L) rule
            else if(end<rule.checkpointAt) rule.copy(checkpointAt=end).also { dao.saveLimit(it) }
            else if(end==rule.checkpointAt) rule
            else {
                // shortcut: long gaps depend on Android event retention; a continuous ledger is needed for complete offline coverage.
                val snapshot=if(rule.checkpointAt>0) snapshots.getOrPut(rule.checkpointAt) { read(rule.checkpointAt,end) } else UsageSnapshot(available=true)
                if(!snapshot.available) rule else {
                    val increment=snapshot.apps.filter { it.packageName in rule.packages() && it.packageName!=blockedPackage }.sumOf { it.durationMs }
                    val updated=rule.copy(usedMs=accumulatedUsage(rule.usedMs,increment),checkpointAt=end)
                    dao.saveLimit(updated)
                    updated
                }
            }
        }
    }
    suspend fun save(value: LimitEntity) = mutex.withLock {
        value.validate()
        val current=checkpointLocked().firstOrNull { it.id==value.id }
        require(value.id==0L || current!=null) { "This restriction was removed" }
        val updated=value.copy(members=(value.packages()-value.packageName).sorted().joinToString(","),
            usedMs=if(value.mode=="PERSISTENT" && current?.mode=="PERSISTENT") current.usedMs else 0,
            checkpointAt=if(value.mode=="PERSISTENT") now() else 0)
        dao.saveLimit(updated)
    }
    suspend fun delete(id: Long)=mutex.withLock { dao.deleteLimit(id) }
}

fun restrictedApp(packageName: String,rules: List<LimitEntity>,usage: UsageSnapshot,now: ZonedDateTime=ZonedDateTime.now()): Boolean =
    RuleEngine.evaluate(rules.filter { (it.mode!="DAILY" && it.mode!="OPENINGS") || usage.available }.map { it.toRule() },
        RuleContext(packageName,now,usedMs=usage.apps.associate { it.packageName to it.durationMs },
            launches=usage.apps.associate { it.packageName to it.openings },
            persistentMs=rules.associate { it.id to it.usedMs }))!=null
