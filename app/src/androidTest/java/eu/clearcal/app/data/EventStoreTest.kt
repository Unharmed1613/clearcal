package eu.clearcal.app.data

import android.Manifest
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.days
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class EventStoreTest {
    @get:Rule val access: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = PhoneEventStore(context)
    private val made = mutableListOf<TestCalendar>()
    private val calendar by lazy { newCalendar() }

    private fun newCalendar(access: Int = Calendars.CAL_ACCESS_OWNER) = TestCalendar(context.contentResolver, access).also { made += it }

    @After fun removeCalendars() = made.forEach { it.remove() }

    private fun read(event: Long, begin: String): EventDetails? = readAt(event, at(begin))
    private fun readAt(event: Long, begin: Long) = runBlocking { store.read(event, Instant.ofEpochMilli(begin)) }
    private fun span(begin: String, end: String) = Span.Timed(Instant.ofEpochMilli(at(begin)), Instant.ofEpochMilli(at(end)))

    // Reading

    @Test fun readsEveryField() {
        val event = calendar.event(
            Events.EVENT_LOCATION to "Main Street 1", Events.DESCRIPTION to "Bring the card", Events.EVENT_COLOR to 0xFF00796B.toInt(),
        )
        calendar.reminder(event, 60)
        calendar.reminder(event, 10)
        calendar.reminder(event, 30, Reminders.METHOD_EMAIL)
        val details = read(event, "2026-12-01T15:00")!!
        assertEquals(
            EventDraft(
                calendar.id, "Dentist", "Main Street 1", "Bring the card", span("2026-12-01T15:00", "2026-12-01T16:00"), BERLIN,
                null, listOf(10, 60), 0xFF00796B.toInt(),
            ),
            details.draft,
        )
        assertEquals(event, details.eventId)
        assertTrue(details.writable)
        assertFalse(details.isSeries || details.hasGuests || details.hasExtraDates)
        assertNull(details.seriesId)
    }

    @Test fun readsTheOccurrenceOfASeries() {
        val event = calendar.event(Events.RRULE to "FREQ=WEEKLY;BYDAY=TU")
        val details = read(event, "2026-12-15T15:00")!!
        assertEquals(span("2026-12-15T15:00", "2026-12-15T16:00"), details.draft.span)
        assertEquals("FREQ=WEEKLY;BYDAY=TU", details.draft.rule)
        assertTrue(details.isSeries)
        assertNull(details.seriesId)
    }

    @Test fun readsAChangedOccurrence() {
        val series = calendar.event(Events.RRULE to "FREQ=WEEKLY")
        val changed = calendar.exception(series, at("2026-12-08T15:00"), Events.DTSTART to at("2026-12-09T10:00"))
        val details = read(changed, "2026-12-09T10:00")!!
        assertEquals(series, details.seriesId)
        assertEquals(Instant.ofEpochMilli(at("2026-12-08T15:00")), details.originalBegin)
        assertTrue(details.isSeries)
        assertNull(details.draft.rule)
        assertEquals(span("2026-12-09T10:00", "2026-12-09T11:00"), details.draft.span)
    }

    @Test fun allDayStaysOnItsDayInNewYork() {
        val event = calendar.event(
            Events.ALL_DAY to 1, Events.EVENT_TIMEZONE to "UTC", Events.DTSTART to utc("2026-12-24"), Events.DTEND to utc("2026-12-26"),
        )
        val draft = readAt(event, utc("2026-12-24"))!!.draft
        assertEquals(Span.AllDay(LocalDate.parse("2026-12-24"), LocalDate.parse("2026-12-25")), draft.span)
        assertEquals(LocalDate.parse("2026-12-24"), draft.span.days(ZoneId.of("America/New_York")).start)
        assertEquals(ZoneOffset.UTC, draft.zone.normalized())
    }

    @Test fun readOnlyCalendarIsNotWritable() {
        val event = newCalendar(Calendars.CAL_ACCESS_READ).event()
        assertFalse(read(event, "2026-12-01T15:00")!!.writable)
    }

    @Test fun someoneElsesInvitationIsNotWritable() {
        val theirs = calendar.event(Events.ORGANIZER to "boss@example.org", Events.GUESTS_CAN_MODIFY to 0)
        calendar.guest(theirs, "boss@example.org")
        calendar.guest(theirs, TestCalendar.OWNER)
        val details = read(theirs, "2026-12-01T15:00")!!
        assertTrue(details.hasGuests)
        assertFalse(details.writable)

        val open = calendar.event(Events.ORGANIZER to "boss@example.org", Events.GUESTS_CAN_MODIFY to 1)
        calendar.guest(open, "boss@example.org")
        assertTrue(read(open, "2026-12-01T15:00")!!.writable)

        val mine = calendar.event(Events.ORGANIZER to TestCalendar.OWNER, Events.GUESTS_CAN_MODIFY to 0)
        calendar.guest(mine, "friend@example.org")
        assertTrue(read(mine, "2026-12-01T15:00")!!.run { writable && hasGuests })
    }

    @Test fun extraDatesAreNoticed() {
        val event = calendar.event(Events.RRULE to "FREQ=WEEKLY;COUNT=5", Events.RDATE to "Europe/Berlin;20261203T150000")
        assertTrue(read(event, "2026-12-01T15:00")!!.hasExtraDates)
    }

    @Test fun missingEventOrOccurrenceIsNull() {
        val event = calendar.event(Events.RRULE to "FREQ=WEEKLY")
        assertNull(read(event, "2026-12-02T15:00"))
        assertNull(read(Long.MAX_VALUE, "2026-12-01T15:00"))
        calendar.exception(event, at("2026-12-08T15:00"), Events.STATUS to Events.STATUS_CANCELED)
        assertNull(read(event, "2026-12-08T15:00"))
    }
}
