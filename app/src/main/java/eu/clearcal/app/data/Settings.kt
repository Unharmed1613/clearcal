package eu.clearcal.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.DayOfWeek

enum class ViewKind { MONTH, WEEK, DAY, AGENDA }

data class Settings(
    val lastView: ViewKind = ViewKind.MONTH,
    /** null follows the region. */
    val weekStart: DayOfWeek? = null,
    val showWeekNumbers: Boolean = true,
    /** null: never chosen, the calendar's own visibility counts. */
    val hiddenCalendars: Set<Long>? = null,
)

interface SettingsStore {
    val settings: Flow<Settings>
    suspend fun update(change: (Settings) -> Settings)
}

private val LAST_VIEW = stringPreferencesKey("last_view")
private val WEEK_START = stringPreferencesKey("week_start")
private val WEEK_NUMBERS = booleanPreferencesKey("week_numbers")
private val HIDDEN_CALENDARS = stringSetPreferencesKey("hidden_calendars")

/** Calendar ids go to [device], which is kept out of the Android backup: they mean other calendars on another phone. */
class DataStoreSettings(
    private val store: DataStore<Preferences>,
    private val device: DataStore<Preferences>,
) : SettingsStore {
    private val updating = Mutex()

    override val settings: Flow<Settings> = combine(store.readable(), device.readable()) { s, d ->
        Settings(
            lastView = ViewKind.entries.find { it.name == s[LAST_VIEW] } ?: ViewKind.MONTH,
            weekStart = DayOfWeek.entries.find { it.name == s[WEEK_START] },
            showWeekNumbers = s[WEEK_NUMBERS] ?: true,
            hiddenCalendars = d[HIDDEN_CALENDARS]?.mapNotNull { it.toLongOrNull() }?.toSet(),
        )
    }.distinctUntilChanged()

    override suspend fun update(change: (Settings) -> Settings) = updating.withLock {
        val old = settings.first()
        val new = change(old)
        if (new.copy(hiddenCalendars = old.hiddenCalendars) != old) {
            store.edit {
                it[LAST_VIEW] = new.lastView.name
                if (new.weekStart == null) it.remove(WEEK_START) else it[WEEK_START] = new.weekStart.name
                it[WEEK_NUMBERS] = new.showWeekNumbers
            }
        }
        if (new.hiddenCalendars != old.hiddenCalendars) {
            device.edit {
                if (new.hiddenCalendars == null) it.remove(HIDDEN_CALENDARS)
                else it[HIDDEN_CALENDARS] = new.hiddenCalendars.map(Long::toString).toSet()
            }
        }
    }
}

/** An unreadable file counts as empty, so the app still starts. */
private fun DataStore<Preferences>.readable(): Flow<Preferences> =
    data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
