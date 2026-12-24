package eu.clearcal.app.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class DueRemindersTest {
    private val newYork = ZoneId.of("America/New_York")
    private val dentist = ReminderSource(occ(timed("2026-12-24T15:00", "2026-12-24T16:00"), "Dentist"), listOf(10, 60))

    /** Times in UTC, Berlin is one hour ahead. */
    private fun due(checked: String, now: String, vararg sources: ReminderSource, zone: ZoneId = BERLIN) =
        dueReminders(sources.toList(), Instant.parse(checked), Instant.parse(now), zone).map { it.title }

    @Test fun `a reminder is due between the last check and now`() {
        assertEquals(listOf("Dentist"), due("2026-12-24T12:59:59Z", "2026-12-24T13:00:00Z", dentist))
        assertEquals(emptyList<String>(), due("2026-12-24T13:00:00Z", "2026-12-24T13:01:00Z", dentist))
        assertEquals(emptyList<String>(), due("2026-12-24T12:00:00Z", "2026-12-24T12:59:59Z", dentist))
    }

    @Test fun `two missed reminders of one event are one`() =
        assertEquals(listOf("Dentist"), due("2026-12-24T12:00:00Z", "2026-12-24T14:30:00Z", dentist))

    @Test fun `finished event does not notify`() {
        assertEquals(emptyList<String>(), due("2026-12-24T12:00:00Z", "2026-12-24T15:00:00Z", dentist))
        assertEquals(listOf("Dentist"), due("2026-12-24T12:00:00Z", "2026-12-24T14:59:00Z", dentist))
    }

    @Test fun `an event without duration still reminds at its start`() {
        val call = ReminderSource(occ(timed("2026-12-24T15:00", "2026-12-24T15:00"), "Call"), listOf(0))
        assertEquals(listOf("Call"), due("2026-12-24T13:59:00Z", "2026-12-24T14:00:08Z", call))
        assertEquals(emptyList<String>(), due("2026-12-24T13:59:00Z", "2026-12-24T15:00:00Z", call))
    }

    @Test fun `an all-day reminder uses the local midnight in New York`() {
        assertEquals(Instant.parse("2026-12-23T14:00:00Z"), reminderTime(allDay("2026-12-24"), 900, newYork))
        val day = ReminderSource(occ(allDay("2026-12-24"), "Christmas Eve"), listOf(900))
        assertEquals(listOf("Christmas Eve"), due("2026-12-23T13:59:00Z", "2026-12-23T14:00:00Z", day, zone = newYork))
        // Over at the local midnight after the last day.
        assertEquals(listOf("Christmas Eve"), due("2026-12-23T13:59:00Z", "2026-12-25T04:59:00Z", day, zone = newYork))
        assertEquals(emptyList<String>(), due("2026-12-23T13:59:00Z", "2026-12-25T05:00:00Z", day, zone = newYork))
    }

    @Test fun `the earliest event comes first`() {
        val early = ReminderSource(occ(timed("2026-12-24T14:30", "2026-12-24T16:00"), "Early"), listOf(10))
        assertEquals(listOf("Early", "Dentist"), due("2026-12-24T12:00:00Z", "2026-12-24T13:55:00Z", dentist, early))
    }
}
