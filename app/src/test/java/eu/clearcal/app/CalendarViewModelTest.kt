package eu.clearcal.app

import eu.clearcal.app.core.BERLIN
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.allDay
import eu.clearcal.app.core.d
import eu.clearcal.app.core.days
import eu.clearcal.app.core.details
import eu.clearcal.app.core.draft
import eu.clearcal.app.core.ms
import eu.clearcal.app.core.occ
import eu.clearcal.app.core.spanOf
import eu.clearcal.app.data.CalendarSource
import eu.clearcal.app.data.EventStore
import eu.clearcal.app.data.Settings
import eu.clearcal.app.data.SettingsStore
import eu.clearcal.app.data.ViewKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {
    private val day = d("2026-12-22")
    private val source = FakeSource()
    private val store = FakeStore()
    private val events = FakeEvents()
    private var now = Now(Instant.parse("2026-12-22T11:00:00Z"), BERLIN)
    private val viewModel by lazy { CalendarViewModel(source, store, events) { now } }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    /** The latest value of the days, kept up to date like a view does. */
    private fun TestScope.watch(from: LocalDate = day, to: LocalDate = day): () -> Map<LocalDate, List<Occurrence>>? {
        var latest: Map<LocalDate, List<Occurrence>>? = null
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.days(from, to).collect { latest = it } }
        return { latest }
    }

    private fun calendar(id: Long, visible: Boolean = true) = PhoneCalendar(id, "Calendar $id", "me", "local", 0, visible)

    @Test fun `hidden calendars are left out`() = runTest {
        source.calendars = listOf(calendar(1), calendar(2))
        source.occurrences = listOf(occ(allDay("2026-12-22"), "One", 1), occ(allDay("2026-12-22"), "Two", 2))
        val days = watch()
        assertEquals(listOf("One", "Two"), days()!!.getValue(day).map { it.title })
        viewModel.setCalendarShown(2, false)
        assertEquals(listOf("One"), days()!!.getValue(day).map { it.title })
        viewModel.setCalendarShown(2, true)
        assertEquals(listOf("One", "Two"), days()!!.getValue(day).map { it.title })
    }

    @Test fun `calendars hidden in the system start hidden, own choice wins afterwards`() = runTest {
        source.calendars = listOf(calendar(1), calendar(2, visible = false))
        source.occurrences = listOf(occ(allDay("2026-12-22"), "One", 1), occ(allDay("2026-12-22"), "Two", 2))
        val days = watch()
        assertEquals(listOf("One"), days()!!.getValue(day).map { it.title })
        viewModel.setCalendarShown(1, false)
        assertEquals(null, days()!![day])
        viewModel.setCalendarShown(2, true)
        assertEquals(listOf("Two"), days()!!.getValue(day).map { it.title })
        assertEquals(setOf(1L), store.settings.value.hiddenCalendars)
    }

    @Test fun `a provider change reloads the days`() = runTest {
        source.calendars = listOf(calendar(1))
        val days = watch()
        assertEquals(emptyMap<LocalDate, List<Occurrence>>(), days())
        source.occurrences = listOf(occ(allDay("2026-12-22"), "New"))
        source.changes.update { it + 1 }
        assertEquals(listOf("New"), days()!!.getValue(day).map { it.title })
    }

    @Test fun `an open event follows provider changes`() = runTest {
        var latest: EventDetails? = null
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.event(1, Instant.EPOCH).collect { latest = it }
        }
        assertEquals(null, latest)
        events.stored = details(draft(title = "New"))
        source.changes.update { it + 1 }
        assertEquals("New", latest!!.draft.title)
    }

    @Test fun `today moves on after midnight and follows when it was selected`() = runTest {
        now = Now(Instant.parse("2026-12-22T22:59:00Z"), BERLIN)
        assertEquals(d("2026-12-22"), viewModel.selectedDay.value)
        now = Now(Instant.parse("2026-12-22T23:01:00Z"), BERLIN)
        viewModel.refresh()
        assertEquals(d("2026-12-23"), viewModel.now.value.today)
        assertEquals(d("2026-12-23"), viewModel.selectedDay.value)
    }

    @Test fun `another selected day stays after midnight`() = runTest {
        viewModel.select(d("2026-12-30"))
        now = Now(Instant.parse("2026-12-22T23:01:00Z"), BERLIN)
        viewModel.refresh()
        assertEquals(d("2026-12-30"), viewModel.selectedDay.value)
        viewModel.goToToday()
        assertEquals(d("2026-12-23"), viewModel.selectedDay.value)
    }

    @Test fun `a new time zone regroups the days`() = runTest {
        source.calendars = listOf(calendar(1))
        source.occurrences = listOf(occ(spanOf(ms("2026-12-22T23:30:00Z"), ms("2026-12-22T23:45:00Z"), false)))
        val days = watch(d("2026-12-20"), d("2026-12-26"))
        assertEquals(setOf(d("2026-12-23")), days()!!.keys)
        now = now.copy(zone = ZoneId.of("America/New_York"))
        viewModel.refresh()
        assertEquals(setOf(d("2026-12-22")), days()!!.keys)
    }

    @Test fun `refresh reads the calendars again after access was granted`() = runTest {
        val days = watch()
        source.calendars = listOf(calendar(1))
        source.occurrences = listOf(occ(allDay("2026-12-22"), "New"))
        viewModel.refresh()
        assertEquals(source.calendars, viewModel.calendars.value)
        assertEquals(listOf("New"), days()!!.getValue(day).map { it.title })
    }

    @Test fun `the last view is stored`() = runTest {
        viewModel.show(ViewKind.AGENDA)
        assertEquals(ViewKind.AGENDA, store.settings.value.lastView)
        assertEquals(ViewKind.AGENDA, viewModel.settings.first { it != null }!!.lastView)
    }

    @Test fun `a failed write keeps the choice and does not crash`() = runTest {
        store.failure = IOException("disk full")
        viewModel.show(ViewKind.WEEK)
        assertEquals(ViewKind.WEEK, viewModel.settings.value!!.lastView)
        store.failure = null
        viewModel.show(ViewKind.DAY)
        assertEquals(ViewKind.DAY, store.settings.value.lastView)
    }

    @Test fun `hours start one hour before now and come back with today`() = runTest {
        assertEquals(11 * 60, viewModel.gridMinute.value)   // 12:00 in Berlin
        viewModel.scrollGrid(300)
        assertEquals(300, viewModel.gridMinute.value)
        viewModel.goToToday()
        assertEquals(11 * 60, viewModel.gridMinute.value)
    }

    @Test fun `the hours do not jump on a refresh`() = runTest {
        viewModel.scrollGrid(300)
        now = Now(Instant.parse("2026-12-22T23:01:00Z"), BERLIN)
        viewModel.refresh()
        assertEquals(300, viewModel.gridMinute.value)
    }

    @Test fun `every tap on today is announced, also when today is selected`() = runTest {
        val before = viewModel.jumps.value
        viewModel.goToToday()
        assertEquals(before + 1, viewModel.jumps.value)
    }

    @Test fun `agenda starts with 90 days and grows by 90`() = runTest {
        assertEquals(d("2027-03-21"), viewModel.agendaEnd.value)
        viewModel.extendAgenda()
        assertEquals(d("2027-06-19"), viewModel.agendaEnd.value)
    }

    @Test fun `agenda stops after five years`() = runTest {
        repeat(50) { viewModel.extendAgenda() }
        assertEquals(d("2031-12-22"), viewModel.agendaEnd.value)
    }
}

private class FakeSource : CalendarSource {
    override val changes = MutableStateFlow(0).let { state -> Changes(state) }
    var calendars = emptyList<PhoneCalendar>()
    var occurrences = emptyList<Occurrence>()
    override suspend fun calendars() = calendars
    override suspend fun occurrences(from: LocalDate, to: LocalDate, zone: ZoneId) =
        occurrences.filter { val days = it.span.days(zone); days.start <= to && days.endInclusive >= from }

    class Changes(private val state: MutableStateFlow<Int>) : Flow<Unit> by state.map({ }) {
        fun update(change: (Int) -> Int) = state.update(change)
    }
}

private class FakeEvents : EventStore {
    var stored: EventDetails? = null
    override suspend fun read(eventId: Long, occurrenceBegin: Instant) = stored
}

private class FakeStore : SettingsStore {
    override val settings = MutableStateFlow(Settings())
    var failure: IOException? = null
    override suspend fun update(change: (Settings) -> Settings) {
        failure?.let { throw it }
        settings.update(change)
    }
}
