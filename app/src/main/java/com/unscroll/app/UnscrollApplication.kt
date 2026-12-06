package com.unscroll.app

import android.app.Application
import androidx.room.Room
import com.unscroll.app.data.*
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@dagger.hilt.android.HiltAndroidApp
class UnscrollApplication : Application() {
    val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO+CoroutineExceptionHandler { _,error ->
        android.util.Log.e("Unscroll","Background update failed",error)
    })
    val database by lazy { Room.databaseBuilder(this, UnscrollDatabase::class.java, "unscroll.db").build() }
    val preferences by lazy { PreferenceStore(this) }
    val usage by lazy { UsageDataSource(this) }
    val boot: Int get()=Settings.Global.getInt(contentResolver,Settings.Global.BOOT_COUNT,0)
    val focus by lazy { FocusController(preferences,database.dao(),SystemClock::elapsedRealtime,{boot},System::currentTimeMillis) }

}
