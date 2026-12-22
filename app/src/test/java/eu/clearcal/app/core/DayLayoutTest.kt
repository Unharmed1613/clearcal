package eu.clearcal.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DayLayoutTest {
    private val day = d("2026-12-22")

    private fun at(begin: String, end: String) = occ(timed("2026-12-22T$begin", "2026-12-22T$end"), "$begin-$end")

    private fun minutes(o: Occurrence, on: String) =
        layoutDay(listOf(o), d(on), BERLIN).map { it.startMinute to it.endMinute }

    @Test fun `side by side when overlapping`() {
        val p = layoutDay(listOf(at("09:00", "11:00"), at("10:00", "12:00")), day, BERLIN)
        assertEquals(listOf(0, 1), p.map { it.column })
        assertEquals(listOf(2, 2), p.map { it.columns })
    }

    @Test fun `touching events do not overlap`() {
        val p = layoutDay(listOf(at("09:00", "10:00"), at("10:00", "11:00")), day, BERLIN)
        assertEquals(listOf(1, 1), p.map { it.columns })
        assertEquals(listOf(0, 0), p.map { it.column })
    }

    @Test fun `free column is used again`() {
        val p = layoutDay(listOf(at("09:00", "12:00"), at("09:00", "10:00"), at("10:00", "11:00")), day, BERLIN)
        assertEquals(listOf(0, 1, 1), p.map { it.column })
        assertEquals(listOf(2, 2, 2), p.map { it.columns })
    }

    @Test fun `cut at midnight`() {
        val o = occ(timed("2026-12-22T22:00", "2026-12-23T02:00"))
        assertEquals(listOf(1320 to 1440), minutes(o, "2026-12-22"))
        assertEquals(listOf(0 to 120), minutes(o, "2026-12-23"))
        assertEquals(emptyList<Pair<Int, Int>>(), minutes(o, "2026-12-24"))
    }

    @Test fun `short event at the end of the day`() =
        assertEquals(listOf(1410 to 1440), minutes(at("23:50", "23:55"), "2026-12-22"))

    @Test fun `spring clock change`() =
        assertEquals(listOf(90 to 210), minutes(occ(timed("2027-03-28T01:30", "2027-03-28T03:30")), "2027-03-28"))

    @Test fun `autumn clock change`() {
        val span = spanOf(ms("2026-10-25T00:30:00Z"), ms("2026-10-25T01:15:00Z"), allDay = false)
        assertEquals(listOf(150 to 180), minutes(occ(span), "2026-10-25"))
    }

    @Test fun `all-day events are left out`() =
        assertEquals(emptyList<Placed>(), layoutDay(listOf(occ(allDay("2026-12-22"))), day, BERLIN))
}
