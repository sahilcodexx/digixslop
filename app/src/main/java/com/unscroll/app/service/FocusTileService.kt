package com.unscroll.app.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.unscroll.app.UnscrollApplication
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

class FocusTileService : TileService() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var listening: Job?=null
    private var clicking=false
    private val app get()=application as UnscrollApplication
    override fun onStartListening() {
        listening?.cancel()
        listening=scope.launch { app.preferences.focus.collectLatest { clock ->
            val remaining=clock.remaining(android.os.SystemClock.elapsedRealtime(),app.boot)
            qsTile?.apply {
                state=if(clock.running && remaining>0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label=if(state==Tile.STATE_ACTIVE) "Pause focus" else if(clock.remainingMs>0 && remaining>0) "Resume focus" else "Focus 25m"
                updateTile()
            }
            if(clock.running && remaining>0) {
                delay(remaining)
                app.focus.reconcile()
            }
        } }
    }
    override fun onStopListening() { listening?.cancel() }
    override fun onClick() {
        unlockAndRun {
            if(!clicking) scope.launch {
                clicking=true
                try {
                    app.focus.reconcile()
                    if(app.preferences.focus.first().remainingMs>0) app.focus.toggle() else app.focus.start(25)
                } finally { clicking=false }
            }
        }
    }
    override fun onDestroy() { scope.cancel();super.onDestroy() }
}
