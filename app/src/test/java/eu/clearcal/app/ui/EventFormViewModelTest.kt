package eu.clearcal.app.ui

import androidx.lifecycle.SavedStateHandle
import eu.clearcal.app.Now
import eu.clearcal.app.core.BERLIN
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.QuickLanguage
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.core.TitleReading
import eu.clearcal.app.core.allDay
import eu.clearcal.app.core.d
import eu.clearcal.app.core.details
import eu.clearcal.app.core.draft
import eu.clearcal.app.core.timed
import eu.clearcal.app.core.withAllDay
import eu.clearcal.app.core.withColor
import eu.clearcal.app.core.withEnd
import eu.clearcal.app.data.FakeEvents
import eu.clearcal.app.data.FakeSource
import eu.clearcal.app.data.FakeStore
import eu.clearcal.app.data.SaveResult
import eu.clearcal.app.data.Settings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class EventFormViewModelTest {
    private val day = d("2026-12-22")
    private val reading = TitleReading(DayOfWeek.MONDAY, QuickLanguage.entries.toSet())
    private val source = FakeSource().apply { calendars = listOf(calendar(1, writable = false), calendar(2), calendar(3)) }
    private val store = FakeStore()
    private val events = FakeEvents()
    private val saved = SavedStateHandle()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun calendar(id: Long, writable: Boolean = true) = PhoneCalendar(id, "Calendar $id", "me", "local", 0, true, writable)
    private fun form(start: FormStart = FormStart.New(day), saved: SavedStateHandle = this.saved) =
        EventFormViewModel(start, events, source, store, saved) { Now(Instant.parse("2026-12-22T13:00:00Z"), BERLIN) }

    private fun edit(details: EventDetails): EventFormViewModel {
        events.stored = details
        return form(FormStart.Edit(details))
    }

    @Test fun `a new event is created from the title line`() {
        val form = form()
        form.type("Dentist Tuesday 3 pm", reading)
        form.save()
        val expected = draft(timed("2026-12-29T15:00", "2026-12-29T16:00"), "Dentist").copy(calendarId = 2)
        assertEquals(listOf(expected), events.created)
        assertEquals(FormStep.Done(d("2026-12-29")), form.step.value)
    }

    @Test fun `new events start with the chosen calendar and reminders`() {
        store.settings.value = Settings(defaultCalendar = 3, timedReminder = 10, allDayReminder = 900)
        val state = form().state.value!!
        assertEquals(3L to listOf(10), state.calendarId to state.reminders)
        val prefilled = draft(allDay("2026-12-30"), "From elsewhere")
        val other = form(FormStart.New(day, prefilled), SavedStateHandle()).state.value!!
        assertEquals(3L to listOf(900), other.calendarId to other.reminders)
        assertEquals("From elsewhere", other.text)
    }

    @Test fun `a deleted default calendar falls back to the first writable one`() {
        store.settings.value = Settings(defaultCalendar = 99)
        assertEquals(2L, form().state.value!!.calendarId)
    }

    @Test fun `the color goes when the other calendar does not know it`() {
        events.colors = mapOf(2L to listOf(5, 6), 3L to listOf(6, 7))
        val form = form()
        assertEquals(listOf(5, 6), form.colors.value)
        form.change { it.withColor(6) }
        form.choose(calendar(3))
        assertEquals(3L to 6, form.state.value!!.run { calendarId to color })
        assertEquals(listOf(6, 7), form.colors.value)
        form.change { it.withColor(7) }
        form.choose(calendar(2))
        assertEquals(2L to null, form.state.value!!.run { calendarId to color })
    }

    @Test fun `without a writable calendar there is no form`() {
        source.calendars = listOf(calendar(1, writable = false))
        val form = form()
        assertEquals(null to FormStep.NoCalendar, form.state.value to form.step.value)
    }

    @Test fun `a failed save keeps the form`() {
        events.result = SaveResult.FAILED
        val form = form()
        form.type("A", reading)
        form.save()
        assertEquals(FormStep.Failed, form.step.value)
        form.dismiss()
        assertEquals("A" to FormStep.Editing, form.state.value!!.text to form.step.value)
        events.result = SaveResult.SAVED
        form.save()
        assertEquals(1, events.created.size)
    }

    @Test fun `an end before the begin is not saved`() {
        val form = form()
        form.change { it.withEnd(day, LocalTime.of(9, 0)) }
        form.save()
        assertEquals(0 to FormStep.Editing, events.created.size to form.step.value)
    }

    @Test fun `an unchanged event is not written`() {
        val form = edit(details(draft(rule = "FREQ=WEEKLY")))
        form.save()
        assertEquals(FormStep.Done(day), form.step.value)
        assertEquals(0, events.updated.size)
    }

    @Test fun `a changed event elsewhere asks, and overwriting keeps their other fields`() {
        val form = edit(details(draft(title = "Old")))
        form.type("Mine", reading)
        events.result = SaveResult.CHANGED_ELSEWHERE
        form.save()
        assertEquals(FormStep.AskOverwrite, form.step.value)
        val theirs = details(draft(title = "Theirs").copy(location = "There"))
        events.stored = theirs
        events.result = SaveResult.SAVED
        form.save(overwrite = true)
        assertEquals(Triple(theirs, theirs.draft.copy(title = "Mine"), SeriesScope.ALL), events.updated.last())
        assertEquals(FormStep.Done(day), form.step.value)
    }

    @Test fun `overwriting keeps the scope that was chosen`() {
        val form = edit(details(draft(rule = "FREQ=WEEKLY")))
        form.type("Mine", reading)
        events.result = SaveResult.CHANGED_ELSEWHERE
        form.save(SeriesScope.THIS)
        form.save(overwrite = true)
        assertEquals(SeriesScope.THIS, events.updated.last().third)
    }

    @Test fun `an event deleted elsewhere can be saved as a new one`() {
        val form = edit(details(draft(title = "Old")))
        form.type("Mine", reading)
        events.result = SaveResult.GONE
        form.save()
        assertEquals(FormStep.Gone, form.step.value)
        events.result = SaveResult.SAVED
        form.saveAsNew()
        assertEquals(listOf("Mine"), events.created.map { it.title })
        assertEquals(FormStep.Done(day), form.step.value)
    }

    /** What saving as a new event creates after [result]. */
    private fun savedAsNew(details: EventDetails, scope: SeriesScope?, result: SaveResult): Pair<FormStep, String?> {
        val form = form(FormStart.Edit(details), SavedStateHandle())
        events.stored = details
        form.type("Mine", reading)
        events.result = result
        form.save(scope)
        val step = form.step.value
        events.result = SaveResult.SAVED
        form.saveAsNew()
        return step to events.created.last().rule
    }

    @Test fun `one occurrence saved as new does not become a second series`() {
        val series = details(draft(title = "Old", rule = "FREQ=WEEKLY"))
        assertEquals(FormStep.Gone to null, savedAsNew(series, SeriesScope.THIS, SaveResult.GONE))
        assertEquals(FormStep.Gone to "FREQ=WEEKLY", savedAsNew(series, SeriesScope.ALL, SaveResult.GONE))
        // The series is still there.
        assertEquals(FormStep.OccurrenceGone to null, savedAsNew(series, SeriesScope.ALL, SaveResult.OCCURRENCE_GONE))
        assertEquals(FormStep.OccurrenceGone to null, savedAsNew(series, SeriesScope.THIS, SaveResult.OCCURRENCE_GONE))
    }

    @Test fun `an event with guests keeps its calendar`() {
        val form = edit(details(hasGuests = true))
        assertFalse(form.canChangeCalendar)
        form.choose(calendar(3))
        assertEquals(1L, form.state.value!!.calendarId)
    }

    @Test fun `an event that is gone while overwriting is noticed`() {
        val form = edit(details())
        form.type("Mine", reading)
        events.stored = null
        form.save(overwrite = true)
        assertEquals(FormStep.Gone, form.step.value)
    }

    @Test fun `a series asks for the scope and names the resets`() {
        val series = details(draft(rule = "FREQ=WEEKLY"))
        val form = edit(series)
        form.change { it.withAllDay(true) }
        events.resets = 2
        form.save()
        val scopes = SeriesScope.entries
        assertEquals(FormStep.AskScope(scopes, scopes.associateWith { if (it == SeriesScope.THIS) 0 else 2 }), form.step.value)
        assertEquals(0, events.updated.size)
        form.save(SeriesScope.THIS_AND_FOLLOWING)
        assertEquals(SeriesScope.THIS_AND_FOLLOWING, events.updated.single().third)
    }

    @Test fun `a changed occurrence is saved without asking`() {
        val form = edit(details(seriesId = 7))
        form.type("Mine", reading)
        form.save()
        assertEquals(SeriesScope.THIS, events.updated.single().third)
    }

    @Test fun `saving twice creates one event`() {
        val gate = CompletableDeferred<Unit>()
        events.gate = gate
        val form = form()
        form.save()
        form.save()
        gate.complete(Unit)
        form.save()
        assertEquals(1, events.created.size)
    }

    @Test fun `the form survives the end of the process`() {
        val form = form()
        form.type("Dentist Tuesday 3 pm", reading)
        form.change { it.copy(location = "Main Street 1") }
        val stored = saved.keys().associateWith { copyOf(saved.get<Any>(it)!!) }
        val again = form(saved = SavedStateHandle(stored))
        assertEquals(form.state.value, again.state.value)
        assertEquals("Main Street 1", again.state.value!!.location)
        assertFalse(again.state.value!!.marks.isEmpty())
    }

    /** What Android does when it ends the process. */
    private fun copyOf(value: Any): Any {
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(value) }.toByteArray()
        return ObjectInputStream(ByteArrayInputStream(bytes)).readObject()
    }
}
