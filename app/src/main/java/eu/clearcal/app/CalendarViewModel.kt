package eu.clearcal.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.groupByDay
import eu.clearcal.app.data.CalendarSource
import eu.clearcal.app.data.Settings
import eu.clearcal.app.data.SettingsStore
import eu.clearcal.app.data.ViewKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Now(val time: Instant, val zone: ZoneId) {
    val today: LocalDate = time.atZone(zone).toLocalDate()
}

private const val AGENDA_STEP = 90L
const val AGENDA_YEARS = 5L

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val source: CalendarSource,
    private val store: SettingsStore,
    private val clock: () -> Now,
) : ViewModel() {
    /** null until loaded, so the start view does not flicker. */
    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _now = MutableStateFlow(clock())
    val now: StateFlow<Now> = _now.asStateFlow()

    /** Shared by all views. */
    private val _selectedDay = MutableStateFlow(_now.value.today)
    val selectedDay: StateFlow<LocalDate> = _selectedDay.asStateFlow()

    /** Counts up whenever the phone's calendars have to be read again. */
    private val reads = MutableStateFlow(0)
    private val loadedCalendars: StateFlow<List<PhoneCalendar>?> =
        reads.mapLatest { source.calendars() }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val calendars: StateFlow<List<PhoneCalendar>> =
        loadedCalendars.map { it.orEmpty() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val agendaDays = MutableStateFlow(AGENDA_STEP)
    val agendaEnd: StateFlow<LocalDate> = combine(_now, agendaDays) { now, days -> agendaEnd(now.today, days) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, agendaEnd(_now.value.today, AGENDA_STEP))

    init {
        viewModelScope.launch { source.changes.collect { reads.update { it + 1 } } }
    }

    /** The shown occurrences by day; days without any are missing. */
    fun days(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, List<Occurrence>>> {
        val zones = _now.map { it.zone }.distinctUntilChanged()
        val found = combine(reads, zones) { _, zone -> zone }.mapLatest { it to source.occurrences(from, to, it) }
        return combine(found, loadedCalendars.filterNotNull(), settings.filterNotNull()) { (zone, all), calendars, settings ->
            val hidden = calendars.filterNot { isShown(it, settings) }.map { it.id }.toSet()
            groupByDay(all.filter { it.calendarId !in hidden }, from, to, zone)
        }.distinctUntilChanged()
    }

    /** Until the user chooses for the first time, the visibility stored on the phone counts. */
    fun isShown(calendar: PhoneCalendar, settings: Settings): Boolean =
        settings.hiddenCalendars?.let { calendar.id !in it } ?: calendar.visibleInSystem

    fun select(day: LocalDate) {
        _selectedDay.value = day
    }

    fun goToToday() = select(_now.value.today)

    fun show(view: ViewKind) = change { it.copy(lastView = view) }

    /** Kept in clearcal only. Changing VISIBLE on the phone would hide the calendar in other apps too. */
    fun setCalendarShown(id: Long, shown: Boolean) = change { settings ->
        val hidden = settings.hiddenCalendars
            ?: calendars.value.filterNot { it.visibleInSystem }.map { it.id }.toSet()
        settings.copy(hiddenCalendars = if (shown) hidden - id else hidden + id)
    }

    fun setWeekStart(day: DayOfWeek?) = change { it.copy(weekStart = day) }

    fun setShowWeekNumbers(show: Boolean) = change { it.copy(showWeekNumbers = show) }

    fun extendAgenda() {
        val today = _now.value.today
        if (agendaEnd(today, agendaDays.value) < today.plusYears(AGENDA_YEARS)) agendaDays.value += AGENDA_STEP
    }

    /** Reads time, zone and calendars again. Today takes the selection along if it was selected. */
    fun refresh() {
        val old = _now.value.today
        _now.value = clock()
        if (_selectedDay.value == old) goToToday()
        reads.update { it + 1 }
    }

    private fun change(change: (Settings) -> Settings) {
        viewModelScope.launch { store.update(change) }
    }
}

private fun agendaEnd(today: LocalDate, days: Long): LocalDate =
    minOf(today.plusDays(days - 1), today.plusYears(AGENDA_YEARS))
