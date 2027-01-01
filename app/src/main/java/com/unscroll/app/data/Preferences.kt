package com.unscroll.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.unscroll.app.domain.FocusClock
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences as StoredPreferences
import kotlinx.coroutines.flow.map
private val Context.preferences by preferencesDataStore("unscroll")
data class Preferences(
    val onboarded: Boolean = false,
    val dynamic: Boolean = false,
    val theme: String = "light",
    val trueBlack: Boolean = false,
    val goalMinutes: Int = 180,
    val focusApps: Set<String> = emptySet(),
    val limitReminders: Boolean = false,
    val focusReminder: Boolean = false,
    val retentionDays: Int = 0,
    val focusScheduleEnabled: Boolean = false,
    val focusScheduleDays: Int = 31,
    val focusScheduleStart: Int = 9 * 60,
    val focusScheduleEnd: Int = 12 * 60,
    val categoryOverrides: Map<String, String> = emptyMap()
)
private fun decodeOverrides(raw: Set<String>?): Map<String, String> = raw.orEmpty().mapNotNull { entry ->
    val idx = entry.indexOf('=')
    if (idx <= 0 || idx == entry.lastIndex) null else entry.substring(0, idx) to entry.substring(idx + 1)
}.toMap()
private fun encodeOverrides(map: Map<String, String>): Set<String> = map.entries.mapTo(mutableSetOf()) { "${it.key}=${it.value}" }

class PreferenceStore(private val store: DataStore<StoredPreferences>) {
    constructor(context: Context): this(context.preferences)
    val values = store.data.map { p -> Preferences(
        p[booleanPreferencesKey("onboarded")] ?: false,
        p[booleanPreferencesKey("dynamic")] ?: false,
        p[stringPreferencesKey("theme")] ?: "light",
        p[booleanPreferencesKey("black")] ?: false,
        p[intPreferencesKey("goal")] ?: 180,
        p[stringSetPreferencesKey("focusApps")] ?: emptySet(),
        p[booleanPreferencesKey("limitReminders")] ?: false,
        p[booleanPreferencesKey("focusReminder")] ?: false,
        p[intPreferencesKey("retentionDays")] ?: 0,
        p[booleanPreferencesKey("focusScheduleEnabled")] ?: false,
        p[intPreferencesKey("focusScheduleDays")] ?: 31,
        p[intPreferencesKey("focusScheduleStart")] ?: (9 * 60),
        p[intPreferencesKey("focusScheduleEnd")] ?: (12 * 60),
        decodeOverrides(p[stringSetPreferencesKey("categoryOverrides")])
    ) }
    suspend fun update(value: Preferences) { store.edit { p ->
        p[booleanPreferencesKey("onboarded")] = value.onboarded; p[booleanPreferencesKey("dynamic")] = value.dynamic
        p[stringPreferencesKey("theme")] = value.theme; p[booleanPreferencesKey("black")] = value.trueBlack; p[intPreferencesKey("goal")] = value.goalMinutes
        p[stringSetPreferencesKey("focusApps")] = value.focusApps
        p[booleanPreferencesKey("limitReminders")] = value.limitReminders
        p[booleanPreferencesKey("focusReminder")] = value.focusReminder
        p[intPreferencesKey("retentionDays")] = value.retentionDays
        p[booleanPreferencesKey("focusScheduleEnabled")] = value.focusScheduleEnabled
        p[intPreferencesKey("focusScheduleDays")] = value.focusScheduleDays
        p[intPreferencesKey("focusScheduleStart")] = value.focusScheduleStart
        p[intPreferencesKey("focusScheduleEnd")] = value.focusScheduleEnd
        p[stringSetPreferencesKey("categoryOverrides")] = encodeOverrides(value.categoryOverrides)
    } }
    val focus = store.data.map { p -> FocusClock(p[longPreferencesKey("remaining")] ?: 0, p[longPreferencesKey("anchor")] ?: 0, p[intPreferencesKey("boot")] ?: -1, p[booleanPreferencesKey("running")] ?: false, p[longPreferencesKey("total")] ?: 0, p[longPreferencesKey("sessionId")] ?: 0) }
    suspend fun saveFocus(clock: FocusClock) { store.edit { p -> p[longPreferencesKey("remaining")] = clock.remainingMs; p[longPreferencesKey("anchor")] = clock.anchorElapsedMs; p[intPreferencesKey("boot")] = clock.bootId; p[booleanPreferencesKey("running")] = clock.running; p[longPreferencesKey("total")] = clock.totalMs; p[longPreferencesKey("sessionId")] = clock.sessionId } }
    suspend fun clear() = store.edit { it.clear() }
}
