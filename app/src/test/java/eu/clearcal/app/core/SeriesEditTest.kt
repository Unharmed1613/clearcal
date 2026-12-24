package eu.clearcal.app.core

import eu.clearcal.app.core.Frequency.DAILY
import eu.clearcal.app.core.Frequency.MONTHLY
import eu.clearcal.app.core.Frequency.WEEKLY
import eu.clearcal.app.core.Frequency.YEARLY
import eu.clearcal.app.core.RepeatEnd.After
import eu.clearcal.app.core.RepeatEnd.On
import eu.clearcal.app.core.SeriesScope.ALL
import eu.clearcal.app.core.SeriesScope.THIS
import eu.clearcal.app.core.SeriesScope.THIS_AND_FOLLOWING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class SeriesEditTest {
    private val tuesday = d("2026-12-22")
    private val cut = Instant.parse("2027-01-05T14:00:00Z")
    private val begin = LocalDateTime.parse("2026-12-22T15:00").atZone(BERLIN)
    private val weekly = details(draft(rule = "FREQ=WEEKLY"))
    private val special = details(draft(rule = "FREQ=WEEKLY;INTERVAL=2;BYDAY=TU,TH"))

    @Test fun `rules the form can show`() {
        assertEquals(SimpleRule(WEEKLY), parseSimpleRule("FREQ=WEEKLY", tuesday))
        assertEquals(SimpleRule(WEEKLY), parseSimpleRule("FREQ=WEEKLY;WKST=MO;INTERVAL=1;BYDAY=TU", tuesday))
        assertEquals(SimpleRule(MONTHLY, After(5)), parseSimpleRule("FREQ=MONTHLY;COUNT=5;BYMONTHDAY=22", tuesday))
        assertEquals(SimpleRule(YEARLY), parseSimpleRule("FREQ=YEARLY;BYMONTH=12;BYMONTHDAY=22", tuesday))
        assertEquals(SimpleRule(DAILY), parseSimpleRule("RRULE:freq=daily", tuesday))
        assertEquals(SimpleRule(DAILY, On(d("2027-01-05"))), parseSimpleRule("FREQ=DAILY;UNTIL=20270105", tuesday))
    }

    @Test fun `rules the form cannot show`() = listOf(
        "FREQ=WEEKLY;INTERVAL=2", "FREQ=WEEKLY;BYDAY=TU,TH", "FREQ=WEEKLY;BYDAY=FR", "FREQ=MONTHLY;BYDAY=2TU", "FREQ=HOURLY",
        "nonsense", "", "FREQ=DAILY;COUNT=x", "FREQ=DAILY;UNTIL=soon", "FREQ=DAILY;COUNT=2;UNTIL=20270105", "FREQ=DAILY;BYDAY=TU",
        "FREQ=DAILY;FREQ=WEEKLY", "FREQ=DAILY;UNTIL=20271399",
    ).forEach { assertNull(it, parseSimpleRule(it, tuesday)) }

    @Test fun `an end date includes that day`() {
        val rule = SimpleRule(WEEKLY, On(d("2027-01-05")))
        assertEquals("FREQ=WEEKLY;UNTIL=20270105T140000Z", rule.toRule(allDay = false, begin))
        assertEquals("FREQ=WEEKLY;UNTIL=20270105", rule.toRule(allDay = true, tuesday.atStartOfDay(ZoneOffset.UTC)))
        assertEquals("FREQ=MONTHLY;COUNT=5", SimpleRule(MONTHLY, After(5)).toRule(allDay = false, begin))
        assertEquals("FREQ=YEARLY", SimpleRule(YEARLY).toRule(allDay = false, begin))
    }

    @Test fun `a UTC end is shown as the local day`() {
        // 00:30 on 6 January in Berlin is still 5 January in UTC.
        val rule = SimpleRule(DAILY, On(d("2027-01-06")))
        val text = rule.toRule(allDay = false, LocalDateTime.parse("2026-12-22T00:30").atZone(BERLIN))
        assertEquals("FREQ=DAILY;UNTIL=20270105T233000Z", text)
        assertEquals(rule, parseSimpleRule(text, tuesday, BERLIN))
    }

    @Test fun `split keeps the total count`() = assertEquals(
        RuleSplit("FREQ=WEEKLY;UNTIL=20270105T135959Z", "FREQ=WEEKLY;COUNT=8"),
        splitRule("FREQ=WEEKLY;COUNT=10", cut, allDay = false, passed = 2),
    )

    @Test fun `split keeps UNTIL and unknown parts for the new series`() = assertEquals(
        RuleSplit(
            "FREQ=WEEKLY;INTERVAL=2;BYDAY=TU,TH;X-A=b;UNTIL=20270105T135959Z",
            "FREQ=WEEKLY;INTERVAL=2;UNTIL=20270601T140000Z;BYDAY=TU,TH;X-A=b",
        ),
        splitRule("FREQ=WEEKLY;INTERVAL=2;UNTIL=20270601T140000Z;BYDAY=TU,TH;X-A=b", cut, allDay = false, passed = 4),
    )

    @Test fun `an all-day split ends on the day before`() = assertEquals(
        RuleSplit("FREQ=DAILY;UNTIL=20270104", "FREQ=DAILY"),
        splitRule("FREQ=DAILY", Instant.parse("2027-01-05T00:00:00Z"), allDay = true, passed = 14),
    )

    @Test fun `moving all to another weekday moves the first one too`() = assertEquals(
        timed("2026-12-02T16:00", "2026-12-02T17:30"),
        moveSeries(
            timed("2026-12-01T15:00", "2026-12-01T16:00"), timed("2026-12-22T15:00", "2026-12-22T16:00"),
            timed("2026-12-23T16:00", "2026-12-23T17:30"), BERLIN,
        ),
    )

    @Test fun `a series keeps its local time across the clock change`() = assertEquals(
        timed("2026-07-07T16:00", "2026-07-07T17:00"),
        moveSeries(
            timed("2026-07-07T15:00", "2026-07-07T16:00"), timed("2026-12-22T15:00", "2026-12-22T16:00"),
            timed("2026-12-22T16:00", "2026-12-22T17:00"), BERLIN,
        ),
    )

    @Test fun `a series moves between all-day and timed`() {
        val first = timed("2026-12-01T15:00", "2026-12-01T16:00")
        val old = timed("2026-12-22T15:00", "2026-12-22T16:00")
        assertEquals(allDay("2026-12-02", "2026-12-03"), moveSeries(first, old, allDay("2026-12-23", "2026-12-24"), BERLIN))
        assertEquals(
            timed("2026-12-01T09:00", "2026-12-01T10:00"),
            moveSeries(allDay("2026-12-01"), allDay("2026-12-22"), timed("2026-12-22T09:00", "2026-12-22T10:00"), BERLIN),
        )
    }

    @Test fun `a moved series keeps its last occurrence and leaves the old weekday`() {
        val old = timed("2026-12-22T15:00", "2026-12-22T16:00")
        val nextDay = timed("2026-12-23T16:00", "2026-12-23T17:00")
        val later = timed("2026-12-22T16:00", "2026-12-22T17:00")
        assertEquals("FREQ=WEEKLY;UNTIL=20270106T150000Z", movedRule("FREQ=WEEKLY;BYDAY=TU;UNTIL=20270105T140000Z", old, nextDay, BERLIN))
        assertEquals("FREQ=WEEKLY;COUNT=3", movedRule("FREQ=WEEKLY;COUNT=3;BYDAY=TU", old, nextDay, BERLIN))
        assertEquals(
            "FREQ=WEEKLY;INTERVAL=2;BYDAY=TU,TH;UNTIL=20270105T150000Z",
            movedRule("FREQ=WEEKLY;INTERVAL=2;BYDAY=TU,TH;UNTIL=20270105T140000Z", old, later, BERLIN),
        )
        assertEquals("FREQ=WEEKLY;BYDAY=TU", movedRule("FREQ=WEEKLY;BYDAY=TU", old, later, BERLIN))
    }

    @Test fun `an end before the last begin does not add an occurrence`() = assertEquals(
        // 01:00 in Berlin on the 5th, so the last one is on 29 December. One hour later still is.
        "FREQ=WEEKLY;UNTIL=20270105T010000Z",
        movedRule(
            "FREQ=WEEKLY;UNTIL=20270105T000000Z", timed("2026-12-22T15:00", "2026-12-22T16:00"),
            timed("2026-12-22T16:00", "2026-12-22T17:00"), BERLIN,
        ),
    )

    @Test fun `the end follows a switch between all-day and timed`() {
        val timed = timed("2026-12-22T15:00", "2026-12-22T16:00")
        val day = allDay("2026-12-22")
        assertEquals("FREQ=WEEKLY;UNTIL=20270105", movedRule("FREQ=WEEKLY;UNTIL=20270105T140000Z", timed, day, BERLIN))
        assertEquals("FREQ=WEEKLY;UNTIL=20270104", movedRule("FREQ=WEEKLY;UNTIL=20270105T135959Z", timed, day, BERLIN))
        assertEquals("FREQ=WEEKLY;UNTIL=20270105T140000Z", movedRule("FREQ=WEEKLY;UNTIL=20270105", day, timed, BERLIN))
        assertEquals("FREQ=WEEKLY;UNTIL=20270106", movedRule("FREQ=WEEKLY;UNTIL=20270105", day, allDay("2026-12-23"), BERLIN))
    }

    @Test fun `stored dates are read and written`() {
        val two = listOf(Instant.parse("2027-01-05T14:00:00Z"), Instant.parse("2027-01-12T14:00:00Z"))
        assertEquals(two, parseDates("20270105T140000Z,20270112T140000Z"))
        assertEquals(two, parseDates("Europe/Berlin;20270105T150000\n20270112T140000Z"))
        assertEquals(listOf(Instant.parse("2027-01-05T00:00:00Z")), parseDates("20270105"))
        assertEquals(emptyList<Instant>(), parseDates("nonsense,"))
        assertEquals("20270105T140000Z,20270112T140000Z", two.asDates(allDay = false))
        assertEquals("20270105,20270112", two.asDates(allDay = true))
    }

    @Test fun `extra dates cannot be moved along`() {
        val extra = weekly.copy(hasExtraDates = true)
        assertEquals(listOf(THIS), editScopes(extra, extra.draft.copy(span = timed("2026-12-22T17:00", "2026-12-22T18:00"))))
    }

    @Test fun `a simple series offers everything`() {
        val moved = weekly.draft.copy(span = timed("2026-12-23T15:00", "2026-12-23T16:00"))
        assertEquals(listOf(THIS, THIS_AND_FOLLOWING, ALL), editScopes(weekly, moved))
        assertEquals(listOf(THIS, THIS_AND_FOLLOWING, ALL), deleteScopes(weekly))
    }

    @Test fun `a rule the form cannot show offers only this occurrence for another day`() {
        val otherDay = special.draft.copy(span = timed("2026-12-23T15:00", "2026-12-23T16:00"))
        val otherTime = special.draft.copy(span = timed("2026-12-22T17:00", "2026-12-22T18:00"))
        assertEquals(listOf(THIS), editScopes(special, otherDay))
        assertEquals(listOf(THIS, THIS_AND_FOLLOWING, ALL), editScopes(special, otherTime))
        // With a new simple rule the day no longer contradicts the rule.
        assertEquals(listOf(THIS_AND_FOLLOWING, ALL), editScopes(special, otherDay.copy(rule = "FREQ=WEEKLY")))
    }

    @Test fun `a monthly or yearly series does not move as a whole into another month`() {
        for (rule in listOf("FREQ=MONTHLY", "FREQ=YEARLY")) {
            val first = details(draft(timed("2027-05-01T15:00", "2027-05-01T16:00"), rule = rule))
            val before = first.draft.copy(span = timed("2027-04-30T15:00", "2027-04-30T16:00"))
            assertEquals(listOf(THIS, THIS_AND_FOLLOWING), editScopes(first, before))
            assertEquals(listOf(THIS), editScopes(first.copy(hasGuests = true), before))
            val sameMonth = first.draft.copy(span = timed("2027-05-02T15:00", "2027-05-02T16:00"))
            assertEquals(listOf(THIS, THIS_AND_FOLLOWING, ALL), editScopes(first, sameMonth))
        }
    }

    @Test fun `a monthly series moves to the chosen day of the month`() {
        fun moved(first: String, old: String, new: String, rule: String) =
            moveSeries(allDay(first), allDay(old), allDay(new), BERLIN, rule)
        assertEquals(allDay("2027-02-27"), moved("2027-02-28", "2027-03-28", "2027-03-27", "FREQ=MONTHLY"))
        // February has no 30th, so the series starts in March.
        assertEquals(allDay("2027-03-30"), moved("2027-02-28", "2027-03-28", "2027-03-30", "FREQ=MONTHLY"))
        assertEquals(allDay("2028-02-29"), moved("2026-02-28", "2028-02-28", "2028-02-29", "FREQ=YEARLY"))
        assertEquals(allDay("2027-03-02"), moved("2027-02-28", "2027-03-07", "2027-03-09", "FREQ=WEEKLY"))
    }

    @Test fun `only an event without guests, extra dates and series can change its calendar`() {
        assertEquals(listOf(true, true), listOf(details(), weekly).map { it.canChangeCalendar })
        val others = listOf(details(hasGuests = true), details(hasExtraDates = true), details(seriesId = 9))
        assertEquals(listOf(false, false, false), others.map { it.canChangeCalendar })
    }

    @Test fun `scopes with guests, extra dates and changed occurrences`() {
        val title = weekly.draft.copy(title = "New")
        assertEquals(listOf(THIS, ALL), editScopes(weekly.copy(hasGuests = true), title))
        assertEquals(listOf(THIS, ALL), editScopes(weekly.copy(hasExtraDates = true), title))
        assertEquals(listOf(THIS, ALL), deleteScopes(weekly.copy(hasGuests = true)))
        assertEquals(listOf(THIS, ALL), deleteScopes(weekly.copy(hasExtraDates = true)))
        assertEquals(listOf(THIS_AND_FOLLOWING, ALL), editScopes(weekly, weekly.draft.copy(rule = "FREQ=DAILY")))
        assertEquals(listOf(ALL), editScopes(weekly, weekly.draft.copy(calendarId = 2)))
        val changed = details(draft(), seriesId = 9)
        assertEquals(listOf(THIS), editScopes(changed, changed.draft.copy(title = "New")))
        assertEquals(listOf(THIS, THIS_AND_FOLLOWING, ALL), deleteScopes(changed))
        val single = details()
        assertEquals(listOf(ALL), editScopes(single, single.draft.copy(title = "New")))
        assertEquals(listOf(ALL), deleteScopes(single))
    }
}
