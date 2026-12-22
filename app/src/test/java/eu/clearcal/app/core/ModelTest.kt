package eu.clearcal.app.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId

class ModelTest {
    @Test fun `all-day stays on its day west of UTC`() {
        val s = spanOf(ms("2026-12-24T00:00:00Z"), ms("2026-12-25T00:00:00Z"), allDay = true)
        assertEquals(d("2026-12-24")..d("2026-12-24"), s.days(ZoneId.of("America/New_York")))
    }

    @Test fun `all-day over several days ends on its last day`() {
        val s = spanOf(ms("2026-12-24T00:00:00Z"), ms("2026-12-27T00:00:00Z"), allDay = true)
        assertEquals(d("2026-12-24")..d("2026-12-26"), s.days(BERLIN))
    }

    @Test fun `all-day without duration keeps its day`() {
        val s = spanOf(ms("2026-12-24T00:00:00Z"), ms("2026-12-24T00:00:00Z"), allDay = true)
        assertEquals(d("2026-12-24")..d("2026-12-24"), s.days(BERLIN))
    }

    @Test fun `event ending at midnight does not touch the next day`() =
        assertEquals(d("2026-12-22")..d("2026-12-22"), timed("2026-12-22T20:00", "2026-12-23T00:00").days(BERLIN))

    @Test fun `event without duration keeps its day, also at midnight`() =
        assertEquals(d("2026-12-22")..d("2026-12-22"), timed("2026-12-22T00:00", "2026-12-22T00:00").days(BERLIN))

    @Test fun `end before begin counts as no duration`() =
        assertEquals(d("2026-12-22")..d("2026-12-22"), timed("2026-12-22T10:00", "2026-12-21T10:00").days(BERLIN))

    @Test fun `multi-day event appears on every day inside the range only`() {
        val o = occ(timed("2026-12-22T22:00", "2026-12-25T01:00"))
        val days = groupByDay(listOf(o), d("2026-12-23"), d("2026-12-24"), BERLIN)
        assertEquals(setOf(d("2026-12-23"), d("2026-12-24")), days.keys)
    }

    @Test fun `days come in ascending order`() {
        val list = listOf(occ(allDay("2026-12-24")), occ(allDay("2026-12-22")))
        val days = groupByDay(list, d("2026-12-01"), d("2026-12-31"), BERLIN)
        assertEquals(listOf(d("2026-12-22"), d("2026-12-24")), days.keys.toList())
    }

    @Test fun `all-day first, then by begin, then by title`() {
        val list = listOf(
            occ(timed("2026-12-22T09:00", "2026-12-22T10:00"), "B"),
            occ(timed("2026-12-22T09:00", "2026-12-22T10:00"), "A"),
            occ(timed("2026-12-22T08:00", "2026-12-22T09:00"), "Z"),
            occ(allDay("2026-12-22"), "Urlaub"),
        )
        val day = groupByDay(list, d("2026-12-22"), d("2026-12-22"), BERLIN).getValue(d("2026-12-22"))
        assertEquals(listOf("Urlaub", "Z", "A", "B"), day.map { it.title })
    }

    @Test fun `one dot per calendar, three at most`() {
        val day = listOf(1L, 1L, 2L, 3L, 4L).map { occ(allDay("2026-12-22"), calendarId = it) }
        assertEquals(listOf(10, 20, 30), calendarDots(day))
    }

    @Test fun `times of a one-day event`() {
        assertEquals(DayTime.Range(t("09:00"), t("10:30")), at("2026-12-22T09:00", "2026-12-22T10:30", "2026-12-22"))
        assertEquals(DayTime.Range(t("20:00"), t("00:00")), at("2026-12-22T20:00", "2026-12-23T00:00", "2026-12-22"))
        assertEquals(DayTime.From(t("09:00")), at("2026-12-22T09:00", "2026-12-22T09:00", "2026-12-22"))
    }

    @Test fun `times of an event over several days`() {
        fun on(day: String) = at("2026-12-22T22:00", "2026-12-24T01:00", day)
        assertEquals(DayTime.From(t("22:00")), on("2026-12-22"))
        assertEquals(DayTime.WholeDay, on("2026-12-23"))
        assertEquals(DayTime.Until(t("01:00")), on("2026-12-24"))
    }

    @Test fun `last day up to midnight is a whole day`() =
        assertEquals(DayTime.WholeDay, at("2026-12-22T22:00", "2026-12-24T00:00", "2026-12-23"))

    @Test fun `all-day event is a whole day`() =
        assertEquals(DayTime.WholeDay, allDay("2026-12-22").timeOn(d("2026-12-22"), BERLIN))

    @Test fun `text takes the color with more contrast`() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertEquals(black, textOn(white))
        assertEquals(white, textOn(black))
        assertEquals(black, textOn(0xFFF6BF26.toInt()))   // banana
        assertEquals(white, textOn(0xFF3F51B5.toInt()))   // blueberry
    }

    private fun t(text: String) = LocalTime.parse(text)
    private fun at(begin: String, end: String, day: String) = timed(begin, end).timeOn(d(day), BERLIN)
}
