package com.unscroll.app

import android.app.Application
import androidx.room.Room
import com.unscroll.app.data.*

@dagger.hilt.android.HiltAndroidApp
class UnscrollApplication : Application() {
    val database by lazy { Room.databaseBuilder(this, UnscrollDatabase::class.java, "unscroll.db").build() }
    val preferences by lazy { PreferenceStore(this) }
    val usage by lazy { UsageDataSource(this) }
}
