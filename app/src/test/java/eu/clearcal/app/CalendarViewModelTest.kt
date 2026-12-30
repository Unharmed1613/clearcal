package eu.clearcal.app

import androidx.lifecycle.ViewModelStore
import eu.clearcal.app.core.AgendaDay
import eu.clearcal.app.core.BERLIN
import eu.clearcal.app.core.Task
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
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.core.spanOf
import eu.clearcal.app.core.timed
import eu.clearcal.app.data.FakeEvents
import eu.clearcal.app.data.FakeSource
import eu.clearcal.app.data.FakeStore
import eu.clearcal.app.data.FakeTasks
import eu.clearcal.app.data.SaveResult
import eu.clearcal.app.data.ViewKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
    private val tasks = FakeTasks()
    private var now = Now(Instant.parse("2026-12-22T11:00:00Z"), BERLIN)
    private val viewModel by lazy { CalendarViewModel(source, store, events, CoroutineScope(Dispatchers.Main), tasks) { now } }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    /** The latest value of the days, kept up to date like a view does. */
    private fun TestScope.watch(from: LocalDate = day, to: LocalDate = day): () -> Map<LocalDate, List<Occurrence>>? {
        var latest: Map<LocalDate, List<Occurrence>>? = null
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.days(from, to).collect { latest = it } }
        return { latest }
    }

    private fun calendar(id: Long, visible: Boolean = true) = PhoneCalendar(id, "Calendar $id", "me", "local", 0, visible)

    private fun TestScope.agenda(to: LocalDate = day.plusDays(1)): () -> List<AgendaDay> {
        var latest = emptyList<AgendaDay>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.agenda(day, to).collect { latest = it } }
        return { latest }
    }

    private val task = Task(1, "Taxes", day, null, color = 0, seenDue = 0)

    @Test fun `empty days show once chosen`() = runTest {
        val agenda = agenda()
        assertEquals(emptyList<AgendaDay>(), agenda())
        viewModel.setShowEmptyDays(true)
        assertEquals(listOf(day, day.plusDays(1)), agenda().map { it.day })
    }

    @Test fun `tasks show only when chosen and allowed`() = runTest {
        tasks.tasks = listOf(task)
        val agenda = agenda()
        assertEquals(emptyList<AgendaDay>(), agenda())
        viewModel.setShowTasks(true)
        assertEquals(listOf(task), agenda().single().tasks)
        tasks.allowed = false
        viewModel.refresh()
        assertEquals(emptyList<AgendaDay>(), agenda())
    }

    @Test fun `a change in the task app reloads`() = runTest {
        viewModel.setShowTasks(true)
        val agenda = agenda()
        tasks.tasks = listOf(task)
        tasks.version.value++
        assertEquals(listOf(task), agenda().single().tasks)
    }

    @Test fun `a checked off task is gone`() = runTest {
        tasks.tasks = listOf(task)
        viewModel.setShowTasks(true)
        val agenda = agenda()
        viewModel.complete(task)
        assertEquals(emptyList<AgendaDay>(), agenda())
        assertEquals(false, viewModel.checkOffFailed.value)
    }

    @Test fun `a refused check off leaves the task and says so`() = runTest {
        tasks.tasks = listOf(task)
        tasks.refuses = true
        viewModel.setShowTasks(true)
        val agenda = agenda()
        viewModel.complete(task)
        assertEquals(listOf(task), agenda().single().tasks)
        assertEquals(true, viewModel.checkOffFailed.value)
    }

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

    // Colors

    @Test fun `an own calendar color replaces the one of the phone`() = runTest {
        source.calendars = listOf(calendar(1), calendar(2))
        // Without a color of its own an event has the one of its calendar.
        source.occurrences = listOf(occ(allDay("2026-12-22"), "One", 1).copy(color = 10), occ(allDay("2026-12-22"), "Two", 2).copy(color = 20))
        val days = watch()
        viewModel.setCalendarColor(1, 77)
        assertEquals(listOf(77 to 77, 20 to 20), days()!!.getValue(day).map { it.color to it.calendarColor })
        assertEquals(listOf(77, 0), viewModel.calendars.value.map { it.color })
        viewModel.setCalendarColor(1, null)
        assertEquals(listOf(10 to 10, 20 to 20), days()!!.getValue(day).map { it.color to it.calendarColor })
        assertEquals(emptyMap<Long, Int>(), store.settings.value.calendarColors)
    }

    @Test fun `an event with its own color keeps it`() = runTest {
        source.calendars = listOf(calendar(1))
        source.occurrences = listOf(occ(allDay("2026-12-22"), "One", 1).copy(color = 5))
        val days = watch()
        viewModel.setCalendarColor(1, 77)
        assertEquals(listOf(5 to 77), days()!!.getValue(day).map { it.color to it.calendarColor })
    }

    // Deleting

    private val dentist = occ(timed("2026-12-22T15:00", "2026-12-22T16:00"), "Dentist")
    private fun titles(days: Map<LocalDate, List<Occurrence>>?) = days.orEmpty().values.flatten().map { it.title }

    /** The occurrences and the details of the first one. */
    private fun TestScope.shows(vararg occurrences: Occurrence): () -> Map<LocalDate, List<Occurrence>>? {
        source.calendars = listOf(calendar(1))
        source.occurrences = occurrences.toList()
        return watch(to = d("2027-01-31"))
    }

    @Test fun `a deleted event disappears at once and is deleted after five seconds`() = deleting {
        val days = shows(dentist)
        val details = details(draft(dentist.span))
        viewModel.delete(details, SeriesScope.ALL)
        assertEquals(emptyList<String>(), titles(days()))
        assertEquals(details, viewModel.undoable.value)
        advanceTimeBy(4_900)
        assertEquals(0, events.deleted.size)
        advanceTimeBy(200)
        assertEquals(listOf(details to SeriesScope.ALL), events.deleted)
        assertEquals(null, viewModel.undoable.value)
        assertEquals(false, viewModel.deleteFailed.value)
    }

    @Test fun `a deleted event stays hidden until the phone has deleted it`() = deleting {
        val days = shows(dentist)
        val gate = CompletableDeferred<Unit>()
        events.gate = gate
        viewModel.delete(details(draft(dentist.span)), SeriesScope.ALL)
        advanceTimeBy(6_000)
        assertEquals(emptyList<String>(), titles(days()))
        source.occurrences = emptyList()
        gate.complete(Unit)
        assertEquals(emptyList<String>(), titles(days()))
        // Whatever the phone shows afterwards counts again.
        source.occurrences = listOf(dentist)
        source.changes.update { it + 1 }
        assertEquals(listOf("Dentist"), titles(days()))
    }

    @Test fun `undo within five seconds writes nothing`() = deleting {
        val days = shows(dentist)
        viewModel.delete(details(draft(dentist.span)), SeriesScope.ALL)
        advanceTimeBy(4_000)
        viewModel.undoDelete()
        assertEquals(listOf("Dentist"), titles(days()))
        assertEquals(null, viewModel.undoable.value)
        advanceTimeBy(10_000)
        assertEquals(0, events.deleted.size)
    }

    @Test fun `a second delete does not cancel the first`() = deleting {
        val other = occ(timed("2026-12-23T15:00", "2026-12-23T16:00"), "Other").copy(eventId = 2)
        val days = shows(dentist, other)
        val first = details(draft(dentist.span))
        viewModel.delete(first, SeriesScope.ALL)
        advanceTimeBy(1_000)
        viewModel.delete(details(draft(other.span)).copy(eventId = 2), SeriesScope.ALL)
        viewModel.undoDelete()
        assertEquals(listOf("Other"), titles(days()))
        advanceTimeBy(10_000)
        assertEquals(listOf(first to SeriesScope.ALL), events.deleted)
    }

    @Test fun `this and following hides later occurrences only, also changed ones`() = deleting {
        fun weekly(day: String, title: String) = occ(timed("${day}T15:00", "${day}T16:00"), title)
        val days = shows(
            weekly("2026-12-22", "1"), weekly("2026-12-29", "2"), weekly("2027-01-05", "3"),
            weekly("2027-01-13", "changed").copy(eventId = 8, seriesId = 1), weekly("2026-12-23", "changed before").copy(eventId = 9, seriesId = 1),
            weekly("2027-01-06", "other").copy(eventId = 2),
        )
        val details = details(draft(timed("2026-12-29T15:00", "2026-12-29T16:00"), rule = "FREQ=WEEKLY"))
        viewModel.delete(details, SeriesScope.THIS_AND_FOLLOWING)
        assertEquals(listOf("1", "changed before", "other"), titles(days()))
        viewModel.undoDelete()
        viewModel.delete(details, SeriesScope.THIS)
        assertEquals(listOf("1", "changed before", "3", "other", "changed"), titles(days()))
        viewModel.undoDelete()
        viewModel.delete(details, SeriesScope.ALL)
        assertEquals(listOf("other"), titles(days()))
    }

    @Test fun `a failed delete brings the event back and says so`() = deleting {
        val days = shows(dentist)
        events.result = SaveResult.FAILED
        viewModel.delete(details(draft(dentist.span)), SeriesScope.ALL)
        advanceTimeBy(5_100)
        assertEquals(listOf("Dentist"), titles(days()))
        assertEquals(true, viewModel.deleteFailed.value)
        viewModel.deleteFailureSeen()
        assertEquals(false, viewModel.deleteFailed.value)
    }

    @Test fun `an event changed within the five seconds is not deleted`() = deleting {
        val days = shows(dentist)
        events.result = SaveResult.CHANGED_ELSEWHERE
        viewModel.delete(details(draft(dentist.span)), SeriesScope.ALL)
        advanceTimeBy(5_100)
        assertEquals(listOf("Dentist") to true, titles(days()) to viewModel.deleteFailed.value)
    }

    @Test fun `an event that is gone already counts as deleted`() = deleting {
        shows(dentist)
        events.result = SaveResult.GONE
        viewModel.delete(details(draft(dentist.span)), SeriesScope.ALL)
        advanceTimeBy(5_100)
        assertEquals(false, viewModel.deleteFailed.value)
    }

    /** With the five seconds on the clock of the test. */
    private fun deleting(test: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        test()
    }

    /** What Android does when the user goes back out of the app. */
    private fun leave() = ViewModelStore().run {
        put("calendar", viewModel)
        clear()
    }

    @Test fun `leaving the app deletes without waiting for the undo time`() = deleting {
        shows(dentist)
        viewModel.delete(details(draft(dentist.span)), SeriesScope.ALL)
        assertEquals(0, events.deleted.size)
        leave()
        assertEquals(listOf(details(draft(dentist.span)) to SeriesScope.ALL), events.deleted)
    }

    @Test fun `leaving the app deletes nothing twice and nothing taken back`() = deleting {
        shows(dentist)
        viewModel.delete(details(draft(dentist.span)), SeriesScope.ALL)
        advanceTimeBy(5_100)
        viewModel.delete(details(draft(dentist.span)), SeriesScope.THIS)
        viewModel.undoDelete()
        leave()
        assertEquals(1, events.deleted.size)
    }
}
