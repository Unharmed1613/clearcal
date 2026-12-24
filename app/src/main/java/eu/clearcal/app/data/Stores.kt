package eu.clearcal.app.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import eu.clearcal.app.reminders.ReminderState
import kotlinx.coroutines.flow.first
import java.time.Instant

private val startOverIfDamaged = ReplaceFileCorruptionHandler { emptyPreferences() }

private val Context.settingsStore by preferencesDataStore("settings", startOverIfDamaged)

/** Kept out of the Android backup, see res/xml. */
val Context.deviceStore by preferencesDataStore("device", startOverIfDamaged)

private val REMINDERS_CHECKED = longPreferencesKey("reminders_checked")

fun Context.reminderState(): ReminderState = object : ReminderState {
    private val store = applicationContext.deviceStore
    override suspend fun checked(): Instant? = store.data.first()[REMINDERS_CHECKED]?.let(Instant::ofEpochMilli)
    override suspend fun setChecked(time: Instant) {
        store.edit { it[REMINDERS_CHECKED] = time.toEpochMilli() }
    }
}

fun Context.settings(): SettingsStore = applicationContext.run { DataStoreSettings(settingsStore, deviceStore) }
