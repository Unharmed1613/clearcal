package eu.clearcal.app.data

import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.PALETTE
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.core.SeriesScope.ALL
import eu.clearcal.app.core.SeriesScope.THIS
import eu.clearcal.app.core.SeriesScope.THIS_AND_FOLLOWING
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.days
import eu.clearcal.app.data.SaveResult.CHANGED_ELSEWHERE
import eu.clearcal.app.data.SaveResult.FAILED
import eu.clearcal.app.data.SaveResult.GONE
import eu.clearcal.app.data.SaveResult.NOT_WRITABLE
import eu.clearcal.app.data.SaveResult.SAVED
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
    @get:Rule val access = calendarAccess()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = PhoneEventStore(context)
    private val made = mutableListOf<TestCalendar>()
    private val calendar by lazy { newCalendar() }

    private fun newCalendar(access: Int = Calendars.CAL_ACCESS_OWNER, type: String = CalendarContract.ACCOUNT_TYPE_LOCAL) =
        TestCalendar(context.contentResolver, access, type).also { made += it }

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

    private fun nearest(event: Long, now: String, begin: Instant? = null) =
        runBlocking { store.find(event, begin, Instant.ofEpochMilli(at(now))) }?.occurrenceBegin?.toEpochMilli()

    @Test fun findsTheOccurrenceFromNowOnOrTheLastOne() {
        val single = calendar.event()
        assertEquals(at("2026-12-01T15:00"), nearest(single, "2026-11-01T00:00"))
        assertEquals(at("2026-12-01T15:00"), nearest(single, "2027-11-01T00:00"))
        val series = calendar.event(Events.RRULE to "FREQ=WEEKLY;COUNT=3")
        assertEquals(at("2026-12-01T15:00"), nearest(series, "2026-11-20T00:00"))
        // Still running.
        assertEquals(at("2026-12-08T15:00"), nearest(series, "2026-12-08T15:30"))
        assertEquals(at("2026-12-15T15:00"), nearest(series, "2026-12-08T17:00"))
        assertEquals(at("2026-12-15T15:00"), nearest(series, "2027-03-01T00:00"))
        assertNull(nearest(Long.MAX_VALUE, "2026-12-01T00:00"))
        // Another app may name an occurrence, or a time that is none.
        assertEquals(at("2026-12-15T15:00"), nearest(series, "2026-11-20T00:00", Instant.ofEpochMilli(at("2026-12-15T15:00"))))
        assertEquals(at("2026-12-08T15:00"), nearest(series, "2026-11-20T00:00", Instant.ofEpochMilli(at("2026-12-08T00:00"))))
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

    // Writing

    private fun create(draft: EventDraft) = runBlocking { store.create(draft) }
    private fun update(original: EventDetails, scope: SeriesScope = ALL, change: EventDraft.() -> EventDraft) =
        runBlocking { store.update(original, original.draft.change(), scope) }
    private fun delete(original: EventDetails, scope: SeriesScope = ALL) = runBlocking { store.delete(original, scope) }
    private fun resets(original: EventDetails, scope: SeriesScope, change: EventDraft.() -> EventDraft) =
        runBlocking { store.resetCount(original, original.draft.change(), scope) }

    /** Tuesdays, 1 December to 5 January, unless [rule] says otherwise. */
    private fun series(rule: String = "FREQ=WEEKLY;COUNT=6") = calendar.event(Events.RRULE to rule)
    private fun shown(vararg lines: String) = assertEquals(lines.toList(), calendar.instances())
    private fun hour(day: String, from: Int = 15, title: String = "Dentist") = "${day}T$from:00 ${day}T${from + 1}:00 $title"

    @Test fun createsAnEventWithEverything() {
        val draft = EventDraft(
            calendar.id, "Call", "Home", "Text", span("2026-12-24T10:00", "2026-12-24T10:30"), BERLIN, null, listOf(5, 60), 0xFF2E7D32.toInt(),
        )
        val id = create(draft)!!
        assertEquals(draft, read(id, "2026-12-24T10:00")!!.draft)
        val weekly = create(draft.copy(rule = "FREQ=WEEKLY;COUNT=2", reminders = emptyList()))!!
        assertEquals("FREQ=WEEKLY;COUNT=2", read(weekly, "2026-12-31T10:00")!!.draft.rule)
    }

    @Test fun titleChangeTouchesOnlyTheTitle() {
        val event = calendar.event(
            Events.AVAILABILITY to Events.AVAILABILITY_FREE, Events.ACCESS_LEVEL to Events.ACCESS_PRIVATE, Events.DESCRIPTION to "Text",
            Events.ORGANIZER to TestCalendar.OWNER,
        )
        calendar.reminder(event, 30, Reminders.METHOD_EMAIL)
        calendar.reminder(event, 10)
        calendar.guest(event, "friend@example.org")
        val row = calendar.rowOf(event)
        val reminders = calendar.reminders(event)
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(title = "New") })
        assertEquals(row + (Events.TITLE to "New"), calendar.rowOf(event))
        assertEquals(reminders, calendar.reminders(event))
        assertEquals(listOf("friend@example.org"), calendar.guests(event))
    }

    @Test fun unknownRuleSurvivesATitleChange() {
        val event = series("FREQ=MONTHLY;BYDAY=2TU")
        val row = calendar.rowOf(event)
        assertEquals(SAVED, update(read(event, "2026-12-08T15:00")!!, ALL) { copy(title = "New") })
        assertEquals(row + (Events.TITLE to "New"), calendar.rowOf(event))
    }

    @Test fun onlyChangedRemindersAreWritten() {
        val event = calendar.event()
        val kept = calendar.reminder(event, 10)
        calendar.reminder(event, 60)
        val mail = calendar.reminder(event, 60, Reminders.METHOD_EMAIL)
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(reminders = listOf(10, 30)) })
        val stored = calendar.reminders(event)
        assertEquals(Reminders.METHOD_ALERT to 10, stored[kept])
        assertEquals(Reminders.METHOD_EMAIL to 60, stored[mail])
        assertEquals(listOf(10, 30, 60), stored.values.map { it.second }.sorted())
    }

    @Test fun changedElsewhereIsReportedAndNothingWritten() {
        val event = calendar.event()
        val open = read(event, "2026-12-01T15:00")!!
        update(open) { copy(title = "Theirs", location = "There") }
        val row = calendar.rowOf(event)
        assertEquals(CHANGED_ELSEWHERE, update(open) { copy(title = "Mine", description = "Mine") })
        assertEquals(row, calendar.rowOf(event))
        // Another field is no conflict, and theirs stay.
        assertEquals(SAVED, update(open) { copy(description = "Mine") })
        assertEquals(row + (Events.DESCRIPTION to "Mine"), calendar.rowOf(event))
    }

    @Test fun movedElsewhereIsAChange() {
        val event = calendar.event()
        val open = read(event, "2026-12-01T15:00")!!
        update(open) { copy(span = span("2026-12-02T15:00", "2026-12-02T16:00")) }
        assertEquals(CHANGED_ELSEWHERE, update(open) { copy(span = span("2026-12-03T15:00", "2026-12-03T16:00")) })
        assertEquals(SAVED, update(open) { copy(title = "Mine") })
        shown(hour("2026-12-02", title = "Mine"))
    }

    @Test fun deletedElsewhereIsGone() {
        val event = calendar.event()
        val open = read(event, "2026-12-01T15:00")!!
        assertEquals(SAVED, delete(open))
        assertEquals(GONE, update(open) { copy(title = "Mine") })
        assertEquals(GONE, delete(open))
    }

    @Test fun readOnlyEventsAreNotWritten() {
        val other = newCalendar(Calendars.CAL_ACCESS_READ)
        val open = read(other.event(), "2026-12-01T15:00")!!
        assertEquals(NOT_WRITABLE, update(open) { copy(title = "Mine") })
        assertEquals(NOT_WRITABLE, delete(open))
        assertNull(create(open.draft))
    }

    @Test fun deleteStopsWhenChangedElsewhere() {
        val event = calendar.event()
        val open = read(event, "2026-12-01T15:00")!!
        update(open) { copy(description = "Important") }
        assertEquals(CHANGED_ELSEWHERE, delete(open))
        assertTrue(calendar.hasRow(event))
    }

    @Test fun movingOneOccurrenceLeavesTheOthers() {
        val event = series("FREQ=WEEKLY;COUNT=3")
        calendar.reminder(event, 10)
        val row = calendar.rowOf(event)
        val open = read(event, "2026-12-08T15:00")!!
        assertEquals(SAVED, update(open, THIS) { copy(span = span("2026-12-09T10:00", "2026-12-09T12:00"), reminders = listOf(10, 30)) })
        shown(hour("2026-12-01"), "2026-12-09T10:00 2026-12-09T12:00 Dentist", hour("2026-12-15"))
        assertEquals(row, calendar.rowOf(event))
        assertEquals(listOf(10), calendar.reminders(event).values.map { it.second })
        val moved = calendar.eventIds().last()
        assertEquals(listOf(10, 30), read(moved, "2026-12-09T10:00")!!.draft.reminders)
    }

    @Test fun oneOccurrenceBecomesAllDay() {
        val event = series("FREQ=WEEKLY;COUNT=2")
        val day = Span.AllDay(LocalDate.parse("2026-12-08"), LocalDate.parse("2026-12-08"))
        assertEquals(SAVED, update(read(event, "2026-12-08T15:00")!!, THIS) { copy(span = day, zone = ZoneOffset.UTC) })
        shown(hour("2026-12-01"), "2026-12-08T00:00 2026-12-09T00:00 Dentist")
    }

    @Test fun changingAnAlreadyChangedOccurrenceAgain() {
        val event = series("FREQ=WEEKLY;COUNT=2")
        update(read(event, "2026-12-08T15:00")!!, THIS) { copy(title = "Once") }
        val changed = calendar.eventIds().last()
        assertEquals(SAVED, update(read(changed, "2026-12-08T15:00")!!, THIS) { copy(title = "Twice") })
        assertEquals(listOf(event, changed), calendar.eventIds())
        shown(hour("2026-12-01"), hour("2026-12-08", title = "Twice"))
    }

    @Test fun deletingOneOccurrenceLeavesTheOthers() {
        val event = series("FREQ=WEEKLY;COUNT=3")
        val row = calendar.rowOf(event)
        assertEquals(SAVED, delete(read(event, "2026-12-08T15:00")!!, THIS))
        shown(hour("2026-12-01"), hour("2026-12-15"))
        assertEquals(row, calendar.rowOf(event))
    }

    /** Made on the phone in a calendar with an account, and not synced yet. */
    @Test fun oneOccurrenceBeforeTheFirstSyncLeavesTheOthers() {
        val account = newCalendar(type = "eu.clearcal.test")
        val event = account.event(Events.RRULE to "FREQ=WEEKLY;COUNT=4")
        assertEquals(SAVED, delete(read(event, "2026-12-08T15:00")!!, THIS))
        assertEquals(listOf(hour("2026-12-01"), hour("2026-12-15"), hour("2026-12-22")), account.instances())
        assertEquals(SAVED, update(read(event, "2026-12-15T15:00")!!, THIS) { copy(title = "New") })
        assertEquals(listOf(hour("2026-12-01"), hour("2026-12-15", title = "New"), hour("2026-12-22")), account.instances())
            }

    @Test fun deletingAChangedOccurrenceDoesNotBringTheOldOneBack() {
        val event = series("FREQ=WEEKLY;COUNT=3")
        update(read(event, "2026-12-08T15:00")!!, THIS) { copy(span = span("2026-12-09T10:00", "2026-12-09T11:00")) }
        assertEquals(SAVED, delete(read(calendar.eventIds().last(), "2026-12-09T10:00")!!, THIS))
        shown(hour("2026-12-01"), hour("2026-12-15"))
    }

    @Test fun pastOccurrencesStayAfterASplit() {
        val event = series("FREQ=WEEKLY")
        val before = calendar.instances(to = "2026-12-15T00:00")
        calendar.reminder(event, 30, Reminders.METHOD_EMAIL)
        val open = read(event, "2026-12-15T15:00")!!
        assertEquals(SAVED, update(open, THIS_AND_FOLLOWING) { copy(title = "New", span = span("2026-12-16T09:00", "2026-12-16T10:00")) })
        assertEquals(before, calendar.instances(to = "2026-12-15T00:00"))
        assertEquals(
            listOf("2026-12-16T09:00 2026-12-16T10:00 New", "2026-12-23T09:00 2026-12-23T10:00 New"),
            calendar.instances("2026-12-15T00:00", "2026-12-25T00:00"),
        )
        // The reminder by e-mail goes along.
        assertEquals(listOf(Reminders.METHOD_EMAIL to 30), calendar.reminders(calendar.eventIds().last()).values.toList())
    }

    @Test fun splitKeepsTheTotalCount() {
        val event = series("FREQ=WEEKLY;COUNT=10")
        delete(read(event, "2026-12-08T15:00")!!, THIS)
        update(read(event, "2026-12-15T15:00")!!, THIS) { copy(span = span("2026-12-16T15:00", "2026-12-16T16:00")) }
        val before = calendar.instances()
        assertEquals(9, before.size)
        assertEquals(SAVED, update(read(event, "2026-12-29T15:00")!!, THIS_AND_FOLLOWING) { copy(location = "New") })
        assertEquals(before, calendar.instances())
    }

    @Test fun splitKeepsDeletedOccurrencesDeleted() {
        val event = series("FREQ=WEEKLY;COUNT=6")
        delete(read(event, "2026-12-29T15:00")!!, THIS)
        val before = calendar.instances()
        val open = read(event, "2026-12-15T15:00")!!
        assertEquals(0, resets(open, THIS_AND_FOLLOWING) { copy(location = "New") })
        assertEquals(SAVED, update(open, THIS_AND_FOLLOWING) { copy(location = "New") })
        assertEquals(before, calendar.instances())
    }

    @Test fun splitOnTheFirstOccurrenceChangesTheWholeSeries() {
        val event = series("FREQ=WEEKLY;COUNT=2")
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!, THIS_AND_FOLLOWING) { copy(title = "New") })
        assertEquals(listOf(event), calendar.eventIds())
        shown(hour("2026-12-01", title = "New"), hour("2026-12-08", title = "New"))
    }

    @Test fun deletingThisAndFollowingKeepsThePast() {
        val event = series("FREQ=WEEKLY;COUNT=6")
        update(read(event, "2026-12-22T15:00")!!, THIS) { copy(title = "Changed") }
        assertEquals(SAVED, delete(read(event, "2026-12-15T15:00")!!, THIS_AND_FOLLOWING))
        shown(hour("2026-12-01"), hour("2026-12-08"))
        assertEquals(listOf(event), calendar.eventIds())
    }

    @Test fun deletingFromAChangedOccurrenceOn() {
        val event = series("FREQ=WEEKLY;COUNT=4")
        update(read(event, "2026-12-15T15:00")!!, THIS) { copy(span = span("2026-12-16T10:00", "2026-12-16T11:00")) }
        val changed = read(calendar.eventIds().last(), "2026-12-16T10:00")!!
        assertEquals(SAVED, delete(changed, THIS_AND_FOLLOWING))
        shown(hour("2026-12-01"), hour("2026-12-08"))
    }

    @Test fun deletingAllRemovesChangedOccurrencesToo() {
        val event = series("FREQ=WEEKLY;COUNT=4")
        update(read(event, "2026-12-15T15:00")!!, THIS) { copy(title = "Changed") }
        assertEquals(SAVED, delete(read(calendar.eventIds().last(), "2026-12-15T15:00")!!, ALL))
        shown()
        assertEquals(emptyList<Long>(), calendar.eventIds())
    }

    @Test fun newTimeForAllResetsChangedOccurrences() {
        val event = series("FREQ=WEEKLY;COUNT=4;BYDAY=TU")
        update(read(event, "2026-12-08T15:00")!!, THIS) { copy(title = "Changed") }
        delete(read(event, "2026-12-15T15:00")!!, THIS)
        val open = read(event, "2026-12-22T15:00")!!
        val change: EventDraft.() -> EventDraft = { copy(span = span("2026-12-23T16:00", "2026-12-23T17:00")) }
        assertEquals(2, resets(open, ALL, change))
        assertEquals(0, resets(open, THIS, change))
        assertEquals(SAVED, update(open, ALL, change))
        shown(hour("2026-12-02", 16), hour("2026-12-09", 16), hour("2026-12-16", 16), hour("2026-12-23", 16))
        assertEquals(listOf(event), calendar.eventIds())
    }

    @Test fun titleForAllKeepsChangedOccurrences() {
        val event = series("FREQ=WEEKLY;COUNT=3")
        update(read(event, "2026-12-08T15:00")!!, THIS) { copy(span = span("2026-12-09T10:00", "2026-12-09T11:00")) }
        val open = read(event, "2026-12-15T15:00")!!
        assertEquals(0, resets(open, ALL) { copy(title = "New") })
        assertEquals(SAVED, update(open, ALL) { copy(title = "New") })
        shown(hour("2026-12-01", title = "New"), hour("2026-12-09", 10), hour("2026-12-15", title = "New"))
    }

    @Test fun weeklySeriesKeepsItsLocalTimeAcrossTheClockChange() {
        val event = calendar.event(Events.RRULE to "FREQ=WEEKLY;UNTIL=20261201T140000Z", Events.DTSTART to at("2026-10-13T15:00"))
        val open = read(event, "2026-12-01T15:00")!!
        assertEquals(SAVED, update(open, ALL) { copy(span = span("2026-12-01T16:00", "2026-12-01T17:00")) })
        val all = calendar.instances()
        assertEquals(8, all.size)
        assertEquals(hour("2026-10-13", 16), all.first())
        assertEquals(hour("2026-12-01", 16), all.last())
        assertTrue(all.all { "T16:00 " in it })
    }

    @Test fun addingAndRemovingARepetition() {
        val event = calendar.event()
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(rule = "FREQ=DAILY;COUNT=3") })
        assertNull(calendar.rowOf(event)[Events.DTEND])
        shown(hour("2026-12-01"), hour("2026-12-02"), hour("2026-12-03"))
        assertEquals(SAVED, update(read(event, "2026-12-02T15:00")!!, ALL) { copy(rule = null) })
        assertNull(calendar.rowOf(event)[Events.DURATION])
        shown(hour("2026-12-02"))
    }

    @Test fun switchBetweenAllDayAndTimed() {
        val event = calendar.event()
        val days = Span.AllDay(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-02"))
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(span = days, zone = ZoneOffset.UTC) })
        val row = calendar.rowOf(event)
        assertEquals(listOf("1", "UTC", "${utc("2026-12-01")}", "${utc("2026-12-03")}"),
            listOf(Events.ALL_DAY, Events.EVENT_TIMEZONE, Events.DTSTART, Events.DTEND).map(row::get))
        assertEquals(
            SAVED, update(readAt(event, utc("2026-12-01"))!!) { copy(span = span("2026-12-01T09:00", "2026-12-01T10:00"), zone = BERLIN) },
        )
        shown(hour("2026-12-01", 9).replace("T9", "T09"))
    }

    @Test fun anotherCalendarCreatesFirstThenDeletes() {
        val event = calendar.event(Events.AVAILABILITY to Events.AVAILABILITY_FREE)
        calendar.reminder(event, 10)
        val open = read(event, "2026-12-01T15:00")!!
        val readOnly = newCalendar(Calendars.CAL_ACCESS_READ)
        assertEquals(NOT_WRITABLE, update(open) { copy(calendarId = readOnly.id) })
        assertTrue(calendar.hasRow(event))

        val other = newCalendar()
        assertEquals(SAVED, update(open) { copy(calendarId = other.id, title = "Moved") })
        assertFalse(calendar.hasRow(event))
        val moved = other.eventIds().single()
        assertEquals(open.draft.copy(calendarId = other.id, title = "Moved"), read(moved, "2026-12-01T15:00")!!.draft)
        assertEquals("${Events.AVAILABILITY_FREE}", other.rowOf(moved)[Events.AVAILABILITY])
    }

    @Test fun aSeriesMovesToAnotherCalendarFromItsStart() {
        val event = series("FREQ=WEEKLY;COUNT=3")
        delete(read(event, "2026-12-08T15:00")!!, THIS)
        val before = calendar.instances()
        val other = newCalendar()
        assertEquals(SAVED, update(read(event, "2026-12-15T15:00")!!, ALL) { copy(calendarId = other.id) })
        assertEquals(before, other.instances())
        shown()
    }

    @Test fun whatWouldGetLostInAnotherCalendarStays() {
        val other = newCalendar()
        val invited = calendar.event()
        calendar.guest(invited, TestCalendar.OWNER)
        calendar.guest(invited, "guest@example.org")
        val extra = calendar.event(Events.RRULE to "FREQ=WEEKLY;COUNT=2", Events.RDATE to "20270301T140000Z")
        val series = series("FREQ=WEEKLY;COUNT=3")
        val changed = calendar.exception(series, at("2026-12-08T15:00"), Events.TITLE to "Changed")
        val before = calendar.instances()
        for (event in listOf(invited to "2026-12-01T15:00", extra to "2026-12-01T15:00", changed to "2026-12-08T15:00")) {
            assertEquals(NOT_WRITABLE, update(read(event.first, event.second)!!) { copy(calendarId = other.id) })
        }
        assertEquals(before, calendar.instances())
        assertEquals(emptyList<Long>(), other.eventIds())
        assertEquals(2, calendar.guests(invited).size)
    }

    @Test fun aChangedOccurrenceGetsNoRepetition() {
        val series = series("FREQ=WEEKLY;COUNT=3")
        val changed = calendar.exception(series, at("2026-12-08T15:00"), Events.TITLE to "Changed")
        val before = calendar.instances()
        assertEquals(NOT_WRITABLE, update(read(changed, "2026-12-08T15:00")!!, THIS) { copy(rule = "FREQ=DAILY;COUNT=2") })
        assertEquals(before, calendar.instances())
    }

    @Test fun aMovedSeriesIsNotGone() {
        val series = series("FREQ=WEEKLY;COUNT=3")
        val open = read(series, "2026-12-08T15:00")!!
        update(read(series, "2026-12-01T15:00")!!, ALL) { copy(span = span("2026-12-01T16:00", "2026-12-01T17:00")) }
        val before = calendar.instances()
        assertEquals("OCCURRENCE_GONE", update(open, ALL) { copy(title = "Mine") }.name)
        assertEquals("OCCURRENCE_GONE", delete(open, ALL).name)
        assertEquals(before, calendar.instances())
    }

    @Test fun aMonthlySeriesKeepsItsDayWhenAllMove() {
        val series = calendar.event(Events.DTSTART to at("2027-01-28T15:00"), Events.RRULE to "FREQ=MONTHLY;COUNT=4")
        val open = read(series, "2027-03-28T15:00")!!
        assertEquals(SAVED, update(open, ALL) { copy(span = span("2027-03-27T15:00", "2027-03-27T16:00")) })
        shown(hour("2027-01-27"), hour("2027-02-27"), hour("2027-03-27"), hour("2027-04-27"))
    }

    /** Three weeks known to a server: the second one changed, the third one deleted. */
    private fun syncedSeries(account: TestCalendar): Long {
        val series = account.event(Events.RRULE to "FREQ=WEEKLY;COUNT=3", Events._SYNC_ID to "s1")
        account.reminder(series, 10)
        account.exception(series, at("2026-12-08T15:00"), Events.TITLE to "Changed", Events._SYNC_ID to "s1_1")
        account.exception(series, at("2026-12-15T15:00"), Events.STATUS to Events.STATUS_CANCELED, Events._SYNC_ID to "s1_2")
        assertEquals(listOf(hour("2026-12-01"), hour("2026-12-08", title = "Changed")), account.instances())
        return series
    }

    @Test fun resettingASyncedSeriesMakesANewOne() {
        // For Google, deleting a changed occurrence cancels its date, also in the changed series.
        val account = newCalendar(type = "eu.clearcal.test")
        val series = syncedSeries(account)
        assertEquals(SAVED, update(read(series, "2026-12-01T15:00")!!, ALL) { copy(rule = "FREQ=WEEKLY;COUNT=4") })
        assertEquals(listOf("2026-12-01", "2026-12-08", "2026-12-15", "2026-12-22").map { hour(it) }, account.instances())
        assertFalse(account.hasRow(series))
        assertEquals(listOf(10), read(account.eventIds().single(), "2026-12-15T15:00")!!.draft.reminders)
    }

    @Test fun aSyncedSeriesWithGuestsIsOnlyResetAtAnotherTime() {
        val account = newCalendar(type = "eu.clearcal.test")
        val series = syncedSeries(account)
        account.guest(series, "guest@example.org")
        val before = account.instances()
        assertEquals(NOT_WRITABLE, update(read(series, "2026-12-01T15:00")!!, ALL) { copy(rule = "FREQ=WEEKLY;COUNT=4") })
        assertEquals(before, account.instances())
        val later = span("2026-12-01T16:00", "2026-12-01T17:00")
        assertEquals(SAVED, update(read(series, "2026-12-01T15:00")!!, ALL) { copy(span = later) })
        assertEquals(listOf("2026-12-01", "2026-12-08", "2026-12-15").map { hour(it, 16) }, account.instances())
        assertTrue(account.hasRow(series))
        assertEquals(1, account.guests(series).size)
    }

    @Test fun aFailingBatchChangesNothing() {
        val event = series("FREQ=WEEKLY;COUNT=4")
        val row = calendar.rowOf(event)
        val before = calendar.instances()
        val open = read(event, "2026-12-15T15:00")!!
        assertEquals(FAILED, update(open, THIS_AND_FOLLOWING) { copy(rule = "nonsense") })
        assertEquals(row, calendar.rowOf(event))
        assertEquals(before, calendar.instances())
        assertEquals(listOf(event), calendar.eventIds())
    }

    // Colors

    private fun colors(calendar: TestCalendar) = runBlocking { store.eventColors(calendar.id) }

    @Test fun eventColorIsStoredAndRemoved() {
        assertEquals(PALETTE, colors(calendar))
        val event = calendar.event()
        val row = calendar.rowOf(event)
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(color = PALETTE[3]) })
        assertEquals(PALETTE[3], read(event, "2026-12-01T15:00")!!.draft.color)
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(color = null) })
        assertEquals(row, calendar.rowOf(event))
    }

    @Test fun accountColorsAreWrittenByKey() {
        val account = newCalendar(type = "eu.clearcal.test")
        assertEquals(emptyList<Int>(), colors(account))
        val red = 0xFFD50000.toInt()
        account.color("2", 0xFF33B679.toInt())
        account.color("11", red)
        assertEquals(listOf(0xFF33B679.toInt(), red), colors(account))
        val event = account.event()
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(color = red) })
        assertEquals("11" to "$red", account.rowOf(event).let { it[Events.EVENT_COLOR_KEY] to it[Events.EVENT_COLOR] })
        assertEquals(red, read(event, "2026-12-01T15:00")!!.draft.color)
        assertEquals(SAVED, update(read(event, "2026-12-01T15:00")!!) { copy(color = null) })
        assertEquals(null to null, account.rowOf(event).let { it[Events.EVENT_COLOR_KEY] to it[Events.EVENT_COLOR] })
    }
}
