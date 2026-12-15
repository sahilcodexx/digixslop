package com.unscroll.app.data

import com.unscroll.app.domain.FocusClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One serialized timer for the app, widgets and background completion receiver. */
class FocusController(
    private val preferences: PreferenceStore,
    private val dao: UnscrollDao,
    private val elapsed: () -> Long,
    private val boot: () -> Int,
    private val wall: () -> Long,
    private val completed: suspend () -> Unit = {}
) {
    private val mutex=Mutex()

    internal suspend fun editData(action: suspend () -> Unit) = mutex.withLock { action() }

    suspend fun start(minutes: Int) = mutex.withLock {
        require(minutes in 5..120)
        val current=read()
        if(current.remainingMs>0) {
            if(current.running && current.bootId==boot() && current.remaining(elapsed(),boot())==0L) complete(current)
            else return@withLock
        }
        preferences.saveFocus(FocusClock(minutes*60_000L,elapsed(),boot(),true,
            sessionId=maxOf(wall(),dao.latestFocusId()+1)))
    }

    suspend fun toggle() = mutex.withLock {
        val current=read()
        if(current.remainingMs==0L) return@withLock
        val remaining=current.remaining(elapsed(),boot())
        if(current.running && remaining==0L) complete(current)
        else preferences.saveFocus(current.copy(remainingMs=remaining,anchorElapsedMs=elapsed(),
            bootId=boot(),running=!current.running))
    }

    suspend fun end() = mutex.withLock { preferences.saveFocus(FocusClock(0,0,boot(),false)) }

    suspend fun reconcile() = mutex.withLock {
        val current=read()
        if(current.running && current.bootId!=boot()) preferences.saveFocus(current.copy(running=false))
        else if(current.running && current.remaining(elapsed(),boot())==0L) complete(current)
    }

    private suspend fun read(): FocusClock {
        val current=preferences.focus.first()
        if(current.remainingMs>0 && current.sessionId==0L) {
            val migrated=current.copy(sessionId=maxOf(wall(),dao.latestFocusId()+1))
            preferences.saveFocus(migrated)
            return migrated
        }
        return current
    }

    private suspend fun complete(current: FocusClock) {
        val late=(elapsed()-current.anchorElapsedMs-current.remainingMs).coerceAtLeast(0)
        // Stable IDs make a retried completion safe after a crash between the two stores.
        val inserted=dao.saveFocus(FocusEntity(id=current.sessionId,endedAt=(wall()-late).coerceAtLeast(1),
            durationMs=current.totalMs,label="Focus",completed=true))
        preferences.saveFocus(FocusClock(0,0,boot(),false))
        if(inserted!=-1L) completed()
    }
}
