package eu.clearcal.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.PhoneCalendar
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
    /** Where new events go. null: see [defaultCalendar]. */
    val defaultCalendar: Long? = null,
    /** Minutes before the begin that new events start with. */
    val timedReminder: Int? = null,
    /** Minutes before midnight. */
    val allDayReminder: Int? = null,
    /** The form says only once that Google Calendar may remind too. */
    val googleHintSeen: Boolean = false,
    /** Own colors by calendar, only in clearcal. */
    val calendarColors: Map<Long, Int> = emptyMap(),
    /** The agenda also lists days with nothing on them. */
    val showEmptyDays: Boolean = false,
    /** The agenda also lists the tasks of cleartasks, if it is allowed to. */
    val showTasks: Boolean = false,
    /** AI assistants of the phone may read and add events. */
    val assistantAccess: Boolean = false,
)

/** Until the user chooses for the first time, the visibility stored on the phone counts. */
fun Settings.shows(calendar: PhoneCalendar): Boolean = hiddenCalendars?.let { calendar.id !in it } ?: calendar.visibleInSystem

/** With its own color, if the user chose one. */
fun Settings.colored(calendar: PhoneCalendar): PhoneCalendar =
    calendarColors[calendar.id]?.let { calendar.copy(color = it) } ?: calendar

/** An event with a color of its own keeps it. */
fun Settings.colored(occurrence: Occurrence): Occurrence {
    val color = calendarColors[occurrence.calendarId] ?: return occurrence
    return occurrence.copy(calendarColor = color, color = if (occurrence.color == occurrence.calendarColor) color else occurrence.color)
}

/** The chosen calendar, else the first shown one, else any. null: none can be written. */
fun Settings.defaultCalendar(calendars: List<PhoneCalendar>): PhoneCalendar? {
    val writable = calendars.filter { it.writable }
    return writable.find { it.id == defaultCalendar } ?: writable.firstOrNull(::shows) ?: writable.firstOrNull()
}

interface SettingsStore {
    val settings: Flow<Settings>
    suspend fun update(change: (Settings) -> Settings)
}

private val LAST_VIEW = stringPreferencesKey("last_view")
private val WEEK_START = stringPreferencesKey("week_start")
private val WEEK_NUMBERS = booleanPreferencesKey("week_numbers")
private val HIDDEN_CALENDARS = stringSetPreferencesKey("hidden_calendars")
private val DEFAULT_CALENDAR = longPreferencesKey("default_calendar")
private val CALENDAR_COLORS = stringSetPreferencesKey("calendar_colors")
private val EMPTY_DAYS = booleanPreferencesKey("empty_days")
private val TASKS = booleanPreferencesKey("tasks")
private val ASSISTANT = booleanPreferencesKey("assistant")
private val GOOGLE_HINT = booleanPreferencesKey("google_hint")
private val TIMED_REMINDER = intPreferencesKey("timed_reminder")
private val ALL_DAY_REMINDER = intPreferencesKey("all_day_reminder")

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
            defaultCalendar = d[DEFAULT_CALENDAR],
            googleHintSeen = d[GOOGLE_HINT] ?: false,
            calendarColors = d[CALENDAR_COLORS].orEmpty().mapNotNull(::readColor).toMap(),
            timedReminder = s[TIMED_REMINDER],
            allDayReminder = s[ALL_DAY_REMINDER],
            showEmptyDays = s[EMPTY_DAYS] ?: false,
            // With the permission, which belongs to this phone.
            showTasks = d[TASKS] ?: false,
            // Never taken along to another phone without asking again.
            assistantAccess = d[ASSISTANT] ?: false,
        )
    }.distinctUntilChanged()

    override suspend fun update(change: (Settings) -> Settings) = updating.withLock {
        val old = settings.first()
        val new = change(old)
        // Everything that means only this phone.
        fun Settings.onDevice() = listOf(hiddenCalendars, defaultCalendar, googleHintSeen, calendarColors, showTasks, assistantAccess)
        val movable = old.copy(
            hiddenCalendars = new.hiddenCalendars, defaultCalendar = new.defaultCalendar, googleHintSeen = new.googleHintSeen,
            calendarColors = new.calendarColors, showTasks = new.showTasks, assistantAccess = new.assistantAccess,
        )
        if (new != movable) {
            store.edit {
                it[LAST_VIEW] = new.lastView.name
                it.put(WEEK_START, new.weekStart?.name)
                it[WEEK_NUMBERS] = new.showWeekNumbers
                it.put(TIMED_REMINDER, new.timedReminder)
                it.put(ALL_DAY_REMINDER, new.allDayReminder)
                it[EMPTY_DAYS] = new.showEmptyDays
            }
        }
        if (new.onDevice() != old.onDevice()) {
            device.edit {
                it.put(HIDDEN_CALENDARS, new.hiddenCalendars?.map(Long::toString)?.toSet())
                it.put(DEFAULT_CALENDAR, new.defaultCalendar)
                it.put(CALENDAR_COLORS, new.calendarColors.map { (id, color) -> "$id=$color" }.toSet().ifEmpty { null })
                it.put(GOOGLE_HINT, new.googleHintSeen.takeIf { seen -> seen })
                it.put(TASKS, new.showTasks.takeIf { on -> on })
                it.put(ASSISTANT, new.assistantAccess.takeIf { on -> on })
            }
        }
    }
}

private fun readColor(text: String): Pair<Long, Int>? {
    val id = text.substringBefore('=').toLongOrNull() ?: return null
    return id to (text.substringAfter('=').toIntOrNull() ?: return null)
}

private fun <T> MutablePreferences.put(key: Preferences.Key<T>, value: T?) {
    if (value == null) remove(key) else this[key] = value
}

/** An unreadable file counts as empty, so the app still starts. */
private fun DataStore<Preferences>.readable(): Flow<Preferences> =
    data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
