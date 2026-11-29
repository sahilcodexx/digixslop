package com.unscroll.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.unscroll.app.domain.FocusClock
import kotlinx.coroutines.flow.map
private val Context.preferences by preferencesDataStore("unscroll")
data class Preferences(val onboarded: Boolean = false, val dynamic: Boolean = true, val theme: String = "system", val trueBlack: Boolean = false, val goalMinutes: Int = 180)
class PreferenceStore(private val context: Context) {
    val values = context.preferences.data.map { p -> Preferences(p[booleanPreferencesKey("onboarded")] ?: false, p[booleanPreferencesKey("dynamic")] ?: true, p[stringPreferencesKey("theme")] ?: "system", p[booleanPreferencesKey("black")] ?: false, p[intPreferencesKey("goal")] ?: 180) }
    suspend fun update(value: Preferences) { context.preferences.edit { p ->
        p[booleanPreferencesKey("onboarded")] = value.onboarded; p[booleanPreferencesKey("dynamic")] = value.dynamic
        p[stringPreferencesKey("theme")] = value.theme; p[booleanPreferencesKey("black")] = value.trueBlack; p[intPreferencesKey("goal")] = value.goalMinutes
    } }
    val focus = context.preferences.data.map { p -> FocusClock(p[longPreferencesKey("remaining")] ?: 0, p[longPreferencesKey("anchor")] ?: 0, p[intPreferencesKey("boot")] ?: -1, p[booleanPreferencesKey("running")] ?: false, p[longPreferencesKey("total")] ?: 0) }
    suspend fun saveFocus(clock: FocusClock) { context.preferences.edit { p -> p[longPreferencesKey("remaining")] = clock.remainingMs; p[longPreferencesKey("anchor")] = clock.anchorElapsedMs; p[intPreferencesKey("boot")] = clock.bootId; p[booleanPreferencesKey("running")] = clock.running; p[longPreferencesKey("total")] = clock.totalMs } }
    suspend fun clear() = context.preferences.edit { it.clear() }
}
