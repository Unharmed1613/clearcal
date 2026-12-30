package eu.clearcal.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearcal.app.core.AgendaDay
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.core.Task
import eu.clearcal.app.core.agendaDays
import eu.clearcal.app.core.groupByDay
import eu.clearcal.app.core.isIn
import eu.clearcal.app.data.CalendarSource
import eu.clearcal.app.data.EventStore
import eu.clearcal.app.data.NoTasks
import eu.clearcal.app.data.SaveResult
import eu.clearcal.app.data.Settings
import eu.clearcal.app.data.SettingsStore
import eu.clearcal.app.data.TaskSource
import eu.clearcal.app.data.ViewKind
import eu.clearcal.app.data.colored
import eu.clearcal.app.data.shows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Now(val time: Instant, val zone: ZoneId) {
    val today: LocalDate = time.atZone(zone).toLocalDate()

    /** Minutes since midnight on the clock. */
    val minute: Int = time.atZone(zone).run { hour * 60 + minute }
}

private const val AGENDA_STEP = 90L
private const val UNDO_MILLIS = 5_000L
const val AGENDA_YEARS = 5L

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val source: CalendarSource,
    private val store: SettingsStore,
    private val events: EventStore,
    /** Outlives the view model, for what must not get lost with it. */
    private val lasting: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val taskSource: TaskSource = NoTasks,
    private val clock: () -> Now,
) : ViewModel() {
    /** null until loaded, so the start view does not flicker. */
    private val _settings = MutableStateFlow<Settings?>(null)
    val settings: StateFlow<Settings?> = _settings.asStateFlow()

    private val _now = MutableStateFlow(clock())
    val now: StateFlow<Now> = _now.asStateFlow()

    /** Shared by all views. */
    private val _selectedDay = MutableStateFlow(_now.value.today)
    val selectedDay: StateFlow<LocalDate> = _selectedDay.asStateFlow()

    /** The minute at the top of the hours in week and day, one hour before now at first. */
    private val _gridMinute = MutableStateFlow(hourBeforeNow())
    val gridMinute: StateFlow<Int> = _gridMinute.asStateFlow()

    /** Counts the taps on "Today": they count even if today is selected already. */
    private val _jumps = MutableStateFlow(0)
    val jumps: StateFlow<Int> = _jumps.asStateFlow()

    /** A day the agenda still has to scroll to. */
    private val _target = MutableStateFlow<LocalDate?>(null)
    val target: StateFlow<LocalDate?> = _target.asStateFlow()

    /** Counts up whenever the phone's calendars have to be read again. */
    private val reads = MutableStateFlow(0)
    private val loadedCalendars: StateFlow<List<PhoneCalendar>?> =
        reads.mapLatest { source.calendars() }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val calendars: StateFlow<List<PhoneCalendar>> =
        combine(loadedCalendars, settings) { all, settings -> all.orEmpty().map { settings?.colored(it) ?: it } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val agendaDays = MutableStateFlow(AGENDA_STEP)
    val agendaEnd: StateFlow<LocalDate> = combine(_now, agendaDays) { now, days -> agendaEnd(now.today, days) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, agendaEnd(_now.value.today, AGENDA_STEP))

    /** What was deleted in the app; [doneAt] is the first read that shows the phone without it. */
    private data class Deletion(val details: EventDetails, val scope: SeriesScope, val doneAt: Int? = null)

    private val deletions = MutableStateFlow(emptyMap<Long, Deletion>())
    private var lastDeletion = 0L

    /** Those whose time for undo is not over yet. */
    private val waiting = mutableMapOf<Long, Deletion>()

    /** The event whose deletion can still be taken back. */
    private val _undoable = MutableStateFlow<EventDetails?>(null)
    val undoable: StateFlow<EventDetails?> = _undoable.asStateFlow()

    private val _deleteFailed = MutableStateFlow(false)
    val deleteFailed: StateFlow<Boolean> = _deleteFailed.asStateFlow()

    /** Checked off here, hidden until the task app has answered. */
    private val checking = MutableStateFlow(emptySet<Task>())
    private val _checkOffFailed = MutableStateFlow(false)
    val checkOffFailed: StateFlow<Boolean> = _checkOffFailed.asStateFlow()

    /** Set while tasks are wanted and may be read. */
    private val taskReads: Flow<Pair<Int, ZoneId>?> = combine(
        reads, _now.map { it.zone }, _settings.map { it?.showTasks == true },
    ) { read, zone, wanted -> if (wanted && taskSource.isAllowed()) read to zone else null }.distinctUntilChanged()

    private val foundTasks: Flow<List<Task>> = taskReads.flatMapLatest { read ->
        if (read == null) flowOf(emptyList())
        else taskSource.changes.onStart { emit(Unit) }.mapLatest { taskSource.tasks(read.second) }
    }

    init {
        viewModelScope.launch { _settings.value = store.settings.first() }
        viewModelScope.launch { source.changes.collect { reads.update { it + 1 } } }
    }

    /** The shown occurrences by day; days without any are missing. */
    fun days(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, List<Occurrence>>> {
        val zones = _now.map { it.zone }.distinctUntilChanged()
        val found = combine(reads, zones) { read, zone -> read to zone }
            .mapLatest { (read, zone) -> Triple(read, zone, source.occurrences(from, to, zone)) }
        return combine(
            found, loadedCalendars.filterNotNull(), settings.filterNotNull(), deletions,
        ) { (read, zone, all), calendars, settings, deletions ->
            val hidden = calendars.filterNot(settings::shows).map { it.id }.toSet()
            val deleted = deletions.values.filter { it.doneAt == null || read < it.doneAt }
            val shown = all.filter { it.calendarId !in hidden && deleted.none { (details, scope) -> it.isIn(details, scope) } }
            groupByDay(shown.map(settings::colored), from, to, zone)
        }.distinctUntilChanged()
    }

    fun agenda(from: LocalDate, to: LocalDate): Flow<List<AgendaDay>> = combine(
        days(from, to), foundTasks, checking, settings.filterNotNull(),
    ) { days, tasks, checking, settings -> agendaDays(days, tasks - checking, from, to, settings.showEmptyDays) }.distinctUntilChanged()

    /** The app the tasks come from. null: none installed. */
    fun taskApp(): String? = taskSource.app()
    fun taskPermissions(): Array<String> = taskSource.permissions()
    fun tasksAllowed(): Boolean = taskSource.isAllowed()

    fun complete(task: Task) {
        checking.update { it + task }
        viewModelScope.launch {
            val done = taskSource.complete(task)
            if (!done) _checkOffFailed.value = true
            // Read anew, so that the answer counts and not what was found before.
            reads.update { it + 1 }
            checking.update { it - task }
        }
    }

    fun checkOffFailureSeen() {
        _checkOffFailed.value = false
    }

    fun setAssistantAccess(allowed: Boolean) = change { it.copy(assistantAccess = allowed) }

    fun setShowEmptyDays(show: Boolean) = change { it.copy(showEmptyDays = show) }

    /** Also reads again, as the permission may just have been given. */
    fun setShowTasks(show: Boolean) {
        change { it.copy(showTasks = show) }
        reads.update { it + 1 }
    }

    /** Reads again on every provider change. null: the occurrence is gone. */
    fun event(eventId: Long, occurrenceBegin: Instant): Flow<EventDetails?> =
        reads.mapLatest { events.read(eventId, occurrenceBegin) }.distinctUntilChanged()

    /** For a call from outside, which may not name the occurrence. */
    suspend fun find(eventId: Long, begin: Instant?): EventDetails? = events.find(eventId, begin, clock().time)

    /** Hidden at once, deleted when the time for undo is over. Until then nothing is written, so nothing is deleted if Android ends the app. */
    fun delete(details: EventDetails, scope: SeriesScope) {
        val id = ++lastDeletion
        waiting[id] = Deletion(details, scope)
        deletions.update { it + (id to Deletion(details, scope)) }
        _undoable.value = details
        viewModelScope.launch {
            delay(UNDO_MILLIS)
            if (waiting.remove(id) == null) return@launch
            if (id == lastDeletion) _undoable.value = null
            when (events.delete(details, scope)) {
                SaveResult.SAVED, SaveResult.GONE -> {
                    val next = reads.value + 1
                    deletions.update { it + (id to Deletion(details, scope, next)) }
                    reads.update { it + 1 }
                }
                else -> {
                    deletions.update { it - id }
                    _deleteFailed.value = true
                }
            }
        }
    }

    /** Takes back the latest deletion only. */
    fun undoDelete() {
        if (_undoable.value == null) return
        _undoable.value = null
        waiting -= lastDeletion
        deletions.update { it - lastDeletion }
    }

    /** Going back out of the app is no undo. */
    override fun onCleared() {
        val left = waiting.values.toList()
        lasting.launch { left.forEach { (details, scope) -> events.delete(details, scope) } }
    }

    fun deleteFailureSeen() {
        _deleteFailed.value = false
    }

    fun select(day: LocalDate) {
        _selectedDay.value = day
    }

    /** For an event that was just saved. */
    fun goTo(day: LocalDate) {
        select(day)
        _target.value = day
    }

    fun targetReached() {
        _target.value = null
    }

    fun goToToday() {
        _target.value = null
        select(_now.value.today)
        _gridMinute.value = hourBeforeNow()
        _jumps.update { it + 1 }
    }

    fun scrollGrid(minute: Int) {
        _gridMinute.value = minute
    }

    fun show(view: ViewKind) = change { it.copy(lastView = view) }

    /** Kept in clearcal only. Changing VISIBLE on the phone would hide the calendar in other apps too. */
    fun setCalendarShown(id: Long, shown: Boolean) = change { settings ->
        val hidden = settings.hiddenCalendars
            ?: calendars.value.filterNot { it.visibleInSystem }.map { it.id }.toSet()
        settings.copy(hiddenCalendars = if (shown) hidden - id else hidden + id)
    }

    fun setWeekStart(day: DayOfWeek?) = change { it.copy(weekStart = day) }

    fun setDefaultCalendar(id: Long) = change { it.copy(defaultCalendar = id) }

    fun setTimedReminder(minutes: Int?) = change { it.copy(timedReminder = minutes) }

    fun setAllDayReminder(minutes: Int?) = change { it.copy(allDayReminder = minutes) }

    /** Kept in clearcal only, like the visibility. null: the color of the phone. */
    fun setCalendarColor(id: Long, color: Int?) = change {
        it.copy(calendarColors = if (color == null) it.calendarColors - id else it.calendarColors + (id to color))
    }

    fun setGoogleHintSeen() = change { it.copy(googleHintSeen = true) }

    fun setShowWeekNumbers(show: Boolean) = change { it.copy(showWeekNumbers = show) }

    fun extendAgenda() {
        val today = _now.value.today
        if (agendaEnd(today, agendaDays.value) < today.plusYears(AGENDA_YEARS)) agendaDays.value += AGENDA_STEP
    }

    /** Reads time, zone and calendars again. Today takes the selection along if it was selected. */
    fun refresh() {
        val old = _now.value.today
        _now.value = clock()
        if (_selectedDay.value == old) select(_now.value.today)
        reads.update { it + 1 }
    }

    private fun hourBeforeNow() = (_now.value.minute - 60).coerceAtLeast(0)

    /** Applies at once. If the phone cannot store it, for example without free space, it lasts until the app ends. */
    private fun change(change: (Settings) -> Settings) {
        viewModelScope.launch {
            _settings.filterNotNull().first()
            _settings.update { change(it!!) }
            try {
                store.update(change)
            } catch (_: IOException) {
            }
        }
    }
}

private fun agendaEnd(today: LocalDate, days: Long): LocalDate =
    minOf(today.plusDays(days - 1), today.plusYears(AGENDA_YEARS))
