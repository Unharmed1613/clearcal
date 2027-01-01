package eu.clearcal.app.reminders

import eu.clearcal.app.Now
import eu.clearcal.app.core.BERLIN
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.ReminderSource
import eu.clearcal.app.core.occ
import eu.clearcal.app.core.timed
import eu.clearcal.app.data.FakeSource
import eu.clearcal.app.data.FakeStore
import eu.clearcal.app.data.Settings
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class ReminderCheckTest {
    private val source = FakeSource().apply {
        calendars = listOf(PhoneCalendar(1, "Mine", "me", "local", 0, true))
        reminders = listOf(ReminderSource(occ(timed("2026-12-24T15:00", "2026-12-24T16:00"), "Dentist"), listOf(10, 60)))
    }
    private val settings = FakeStore()
    private val state = object : ReminderState {
        var time: Instant? = Instant.parse("2026-12-24T12:00:00Z")
        override suspend fun checked(): Instant? = time.also { yield() }
        override suspend fun setChecked(time: Instant) {
            this.time = time
        }
    }
    private val shown = mutableListOf<Occurrence>()
    private var now = "2026-12-24T13:00:05Z"
    private fun check() = ReminderCheck(source, settings, state, shown::add) { Now(Instant.parse(now), BERLIN) }

    @Test fun `same reminder notifies once`() = runTest {
        // Android's broadcast and the opened app may come at the same moment.
        List(2) { launch { check().run() } }.joinAll()
        assertEquals(listOf("Dentist"), shown.map { it.title })
        assertEquals(Instant.parse(now), state.time)
    }

    @Test fun `two reminders of one event notify at both times`() = runTest {
        check().run()
        now = "2026-12-24T13:50:00Z"
        check().run()
        assertEquals(2, shown.size)
    }

    @Test fun `missed reminder after restart still comes`() = runTest {
        state.time = Instant.parse("2026-12-21T09:00:00Z")
        now = "2026-12-24T13:55:00Z"
        check().run()
        assertEquals(1, shown.size)
    }

    @Test fun `hidden calendar does not notify`() = runTest {
        settings.settings.value = Settings(hiddenCalendars = setOf(1))
        check().run()
        assertEquals(0, shown.size)
    }

    @Test fun `the notification has the own calendar color`() = runTest {
        settings.settings.value = Settings(calendarColors = mapOf(1L to 77))
        source.reminders = source.reminders!!.map { it.copy(occurrence = it.occurrence.copy(color = 10)) }
        check().run()
        assertEquals(listOf(77), shown.map { it.color })
    }

    @Test fun `the first run ever notifies nothing`() = runTest {
        state.time = null
        check().run()
        assertEquals(0 to Instant.parse(now), shown.size to state.time)
    }

    @Test fun `a clock set back does not silence later reminders`() = runTest {
        state.time = Instant.parse("2027-06-01T00:00:00Z")
        // Nobody opened clearcal since, so the reminder itself is the first to notice.
        check().run()
        assertEquals(1, shown.size)
        assertEquals(Instant.parse(now), state.time)
        now = "2026-12-24T13:50:00Z"
        check().run()
        assertEquals(2, shown.size)
    }

    @Test fun `a clock corrected by seconds notifies once`() = runTest {
        check().run()
        now = "2026-12-24T13:00:02Z"
        check().run()
        assertEquals(1, shown.size)
    }

    @Test fun `every check has the next reminder planned`() = runTest {
        // Android plans only one reminder ahead and does not go on by itself once it was due.
        check().run()
        assertEquals(1, source.planned)
        // The phone corrected its clock: nothing to show, but the next one still has to come.
        now = "2026-12-24T13:00:02Z"
        check().run()
        assertEquals(2, source.planned)
    }

    @Test fun `without calendar access the check does not move on`() = runTest {
        val before = state.time
        source.reminders = null
        check().run()
        assertEquals(before, state.time)
    }
}
