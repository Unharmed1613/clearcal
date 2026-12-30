package eu.clearcal.app.ai

import eu.clearcal.app.Now
import eu.clearcal.app.core.BERLIN
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.allDay
import eu.clearcal.app.core.d
import eu.clearcal.app.core.occ
import eu.clearcal.app.core.timed
import eu.clearcal.app.data.FakeEvents
import eu.clearcal.app.data.FakeSource
import eu.clearcal.app.data.FakeStore
import eu.clearcal.app.data.SaveResult
import eu.clearcal.app.data.Settings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.time.Instant

class AssistantCalendarTest {
    private val source = FakeSource()
    private val store = FakeStore()
    private val events = FakeEvents()
    private val calendar = AssistantCalendar(source, store, events) { Now(Instant.parse("2026-12-30T11:00:00Z"), BERLIN) }

    @Before fun setUp() {
        store.settings.value = Settings(assistantAccess = true, timedReminder = 30, allDayReminder = 360)
        source.calendars = listOf(
            PhoneCalendar(1, "Home", "me", "local", 0, visibleInSystem = true),
            PhoneCalendar(2, "Secret", "me", "local", 0, visibleInSystem = false),
        )
    }

    private fun fails(expected: Class<out Throwable>, block: suspend () -> Unit) {
        assertThrows(expected) { runTest { block() } }
    }

    @Test fun `lists the events of the shown calendars with local times`() = runTest {
        source.occurrences = listOf(
            occ(timed("2026-12-31T19:00", "2026-12-31T20:00"), "Dinner"),
            occ(allDay("2026-12-31", "2027-01-01"), "Trip"),
            occ(allDay("2026-12-31"), "Hidden", calendarId = 2),
        )
        assertEquals(
            listOf(
                FoundEvent("Trip", "2026-12-31", "2027-01-01", isAllDay = true, location = "", calendar = "Home"),
                FoundEvent("Dinner", "2026-12-31T19:00", "2026-12-31T20:00", isAllDay = false, location = "", calendar = "Home"),
            ),
            calendar.list("2026-12-31", "2026-12-31"),
        )
    }

    @Test fun `creates a timed event of an hour with the default reminder`() = runTest {
        val made = calendar.create("Dinner", "2026-12-31T19:00", null, "Rome", null)
        assertEquals(FoundEvent("Dinner", "2026-12-31T19:00", "2026-12-31T20:00", false, "Rome", "Home"), made)
        val draft = events.created.single()
        assertEquals(timed("2026-12-31T19:00", "2026-12-31T20:00"), draft.span)
        assertEquals(listOf(30), draft.reminders)
        assertEquals(1L, draft.calendarId)
    }

    @Test fun `a date without a time is an all-day event up to the last day`() = runTest {
        calendar.create("Trip", "2026-12-31", "2027-01-02", null, null)
        assertEquals(allDay("2026-12-31", "2027-01-02"), events.created.single().span)
        assertEquals(listOf(360), events.created.single().reminders)
    }

    @Test fun `without the switch nothing is read or written`() {
        store.settings.value = Settings()
        fails(AssistantOff::class.java) { calendar.list("2026-12-31", "2026-12-31") }
        fails(AssistantOff::class.java) { calendar.create("A", "2026-12-31", null, null, null) }
        assertEquals(0, events.created.size)
    }

    @Test fun `bad input is refused`() {
        for ((start, end) in listOf("tomorrow" to null, "2026-12-31T19:00" to "2026-12-31T18:00", "2026-12-31" to "2026-12-31T10:00")) {
            fails(IllegalArgumentException::class.java) { calendar.create("A", start, end, null, null) }
        }
        fails(IllegalArgumentException::class.java) { calendar.create(" ", "2026-12-31", null, null, null) }
        fails(IllegalArgumentException::class.java) { calendar.list("2026-12-31", "2026-12-30") }
        fails(IllegalArgumentException::class.java) { calendar.list("2026-01-01", "2027-06-01") }
    }

    @Test fun `an event that is not stored is reported`() {
        events.result = SaveResult.FAILED
        fails(IllegalStateException::class.java) { calendar.create("A", "2026-12-31", null, null, null) }
    }
}
