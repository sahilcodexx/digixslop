package com.unscroll.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.unscroll.app.domain.FocusClock
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences as StoredPreferences
import kotlinx.coroutines.flow.map
private val Context.preferences by preferencesDataStore("unscroll")
data class Preferences(val onboarded: Boolean = false, val dynamic: Boolean = false, val theme: String = "light", val trueBlack: Boolean = false, val goalMinutes: Int = 180, val focusApps: Set<String> = emptySet(), val limitReminders: Boolean = false, val focusReminder: Boolean = false)
class PreferenceStore(private val store: DataStore<StoredPreferences>) {
    constructor(context: Context): this(context.preferences)
    val values = store.data.map { p -> Preferences(p[booleanPreferencesKey("onboarded")] ?: false, p[booleanPreferencesKey("dynamic")] ?: false, p[stringPreferencesKey("theme")] ?: "light", p[booleanPreferencesKey("black")] ?: false, p[intPreferencesKey("goal")] ?: 180, p[stringSetPreferencesKey("focusApps")] ?: emptySet(), p[booleanPreferencesKey("limitReminders")] ?: false, p[booleanPreferencesKey("focusReminder")] ?: false) }
    suspend fun update(value: Preferences) { store.edit { p ->
        p[booleanPreferencesKey("onboarded")] = value.onboarded; p[booleanPreferencesKey("dynamic")] = value.dynamic
        p[stringPreferencesKey("theme")] = value.theme; p[booleanPreferencesKey("black")] = value.trueBlack; p[intPreferencesKey("goal")] = value.goalMinutes
        p[stringSetPreferencesKey("focusApps")] = value.focusApps
        p[booleanPreferencesKey("limitReminders")] = value.limitReminders
        p[booleanPreferencesKey("focusReminder")] = value.focusReminder
    } }
    val focus = store.data.map { p -> FocusClock(p[longPreferencesKey("remaining")] ?: 0, p[longPreferencesKey("anchor")] ?: 0, p[intPreferencesKey("boot")] ?: -1, p[booleanPreferencesKey("running")] ?: false, p[longPreferencesKey("total")] ?: 0, p[longPreferencesKey("sessionId")] ?: 0) }
    suspend fun saveFocus(clock: FocusClock) { store.edit { p -> p[longPreferencesKey("remaining")] = clock.remainingMs; p[longPreferencesKey("anchor")] = clock.anchorElapsedMs; p[intPreferencesKey("boot")] = clock.bootId; p[booleanPreferencesKey("running")] = clock.running; p[longPreferencesKey("total")] = clock.totalMs; p[longPreferencesKey("sessionId")] = clock.sessionId } }
    suspend fun clear() = store.edit { it.clear() }
}
