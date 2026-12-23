package eu.clearcal.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class EventFormTest {
    private val reading = TitleReading(DayOfWeek.MONDAY, QuickLanguage.entries.toSet())
    private val today = d("2026-12-22")

    private fun new(
        now: String = "2026-12-22T14:00", day: LocalDate = LocalDateTime.parse(now).toLocalDate(), timed: Int? = null, allDay: Int? = null,
        prefilled: EventDraft? = null,
    ) = newForm(day, LocalDateTime.parse(now), BERLIN, calendarId = 1, timed, allDay, prefilled)

    private fun FormState.type(text: String) = withText(text, LocalDateTime.parse("2026-12-22T14:00"), reading)
    private fun FormState.times() = "$firstDay $begin – $lastDay $end"
    private fun edit(draft: EventDraft, phone: ZoneId = BERLIN) = editForm(details(draft), phone, LocalDateTime.parse("2026-12-22T14:00"))

    @Test fun `a new event starts at the next full hour for one hour`() {
        assertEquals("2026-12-22 15:00 – 2026-12-22 16:00", new().times())
        assertEquals("2026-12-22 15:00 – 2026-12-22 16:00", new("2026-12-22T14:20").times())
        assertEquals("2026-12-23 00:00 – 2026-12-23 01:00", new("2026-12-22T23:20").times())
        assertEquals("2026-12-22 23:00 – 2026-12-23 00:00", new("2026-12-22T22:20").times())
    }

    @Test fun `another selected day also gets the next full hour`() {
        assertEquals("2026-12-30 15:00 – 2026-12-30 16:00", new(day = d("2026-12-30")).times())
        assertEquals("2026-12-30 00:00 – 2026-12-30 01:00", new("2026-12-22T23:20", d("2026-12-30")).times())
    }

    @Test fun `the title line fills day and time`() {
        val form = new().type("Zahnarzt Dienstag 15 Uhr")
        assertEquals("2026-12-29 15:00 – 2026-12-29 16:00", form.times())
        val draft = form.toDraft(isNew = true)
        assertEquals(draft(timed("2026-12-29T15:00", "2026-12-29T16:00"), "Zahnarzt"), draft)
        assertTrue(new().type("Urlaub 3.2.").allDay)
        assertEquals("2026-12-22 23:00 – 2026-12-23 01:00", new().type("Party 23 bis 1 Uhr").times())
    }

    @Test fun `only a time stays on the day the form was opened for`() =
        assertEquals("2026-12-30 16:00 – 2026-12-30 17:00", new(day = d("2026-12-30")).type("Anruf 16 Uhr").times())

    @Test fun `a time changed by hand is not overwritten by the title line`() {
        val form = new().type("Zahnarzt Dienstag 15 Uhr").withBegin(d("2026-12-29"), LocalTime.of(15, 30)).type("Zahnarzt Dienstag 15 Uhr Freitag")
        assertEquals("2026-12-29 15:30 – 2026-12-29 16:30", form.times())
        // What was read before is still no title, what came later is.
        assertEquals("Zahnarzt Freitag", form.toDraft(isNew = true).title)
        assertEquals("Freitag", new().withBegin(today, LocalTime.of(9, 0)).type("Freitag").toDraft(isNew = true).title)
    }

    @Test fun `removing the phrase brings back the start values`() {
        val form = new(allDay = 900).type("Urlaub 3.2.")
        assertEquals(listOf(900), form.reminders)
        val back = form.type("Urlaub")
        assertEquals("2026-12-22 15:00 – 2026-12-22 16:00", back.times())
        assertFalse(back.allDay)
        assertEquals(emptyList<Int>(), back.reminders)
    }

    @Test fun `tapping a mark keeps the phrase in the title`() {
        val now = LocalDateTime.parse("2026-12-22T14:00")
        val form = new().type("Sonntag kaufen")
        val kept = form.withoutMark(form.marks.single(), now, reading)
        assertEquals(emptyList<IntRange>(), kept.marks)
        assertEquals("Sonntag kaufen", kept.toDraft(isNew = true).title)
        assertEquals(today, kept.firstDay)
        assertEquals("Sonntag kaufen gehen", kept.type("Sonntag kaufen gehen").toDraft(isNew = true).title)
    }

    @Test fun `tapping a mark after changing the time puts the phrase back`() {
        val form = new().type("Zahnarzt Dienstag").withBegin(d("2026-12-30"), LocalTime.NOON)
        val kept = form.withoutMark(form.marks.single(), LocalDateTime.parse("2026-12-22T14:00"), reading)
        assertEquals("Zahnarzt Dienstag", kept.toDraft(isNew = true).title)
        assertEquals(d("2026-12-30"), kept.firstDay)
    }

    @Test fun `moving the begin moves the end along`() {
        assertEquals("2026-12-24 10:00 – 2026-12-24 11:00", new().withBegin(d("2026-12-24"), LocalTime.of(10, 0)).times())
        assertEquals("2026-12-22 23:30 – 2026-12-23 00:30", new().withBegin(today, LocalTime.of(23, 30)).times())
        val days = new().withAllDay(true).withEnd(d("2026-12-24"), LocalTime.NOON).withBegin(d("2026-12-23"), LocalTime.NOON)
        assertEquals(allDay("2026-12-23", "2026-12-25"), days.toDraft(isNew = true).span)
    }

    @Test fun `an end before the begin cannot be saved`() {
        val form = new().withEnd(today, LocalTime.of(14, 0))
        assertTrue(form.endsBeforeBegin)
        assertFalse(form.withEnd(today, LocalTime.of(15, 0)).endsBeforeBegin)
        // All day the clock does not matter.
        assertFalse(form.withAllDay(true).endsBeforeBegin)
        assertTrue(form.withAllDay(true).withEnd(d("2026-12-21"), LocalTime.NOON).endsBeforeBegin)
    }

    @Test fun `a repetition cannot end before it begins`() {
        assertTrue(new().withRepeat(SimpleRule(Frequency.DAILY, RepeatEnd.On(d("2026-12-21")))).repeatEndsBeforeBegin)
        assertFalse(new().withRepeat(SimpleRule(Frequency.DAILY, RepeatEnd.On(today))).repeatEndsBeforeBegin)
    }

    @Test fun `the default reminder follows the all-day switch until changed by hand`() {
        val form = new(timed = 10, allDay = 900)
        assertEquals(listOf(10), form.reminders)
        assertEquals(listOf(900), form.withAllDay(true).reminders)
        assertEquals(listOf(5), form.withReminders(listOf(5)).withAllDay(true).reminders)
    }

    @Test fun `all-day events carry UTC and timed ones the zone of the phone`() {
        val day = new().withAllDay(true).toDraft(isNew = true)
        assertEquals(ZoneOffset.UTC, day.zone)
        assertEquals(allDay("2026-12-22"), day.span)
        val timed = edit(day).withAllDay(false).toDraft(isNew = false)
        assertEquals(BERLIN, timed.zone)
        assertEquals(timed("2026-12-22T15:00", "2026-12-22T16:00"), timed.span)
    }

    @Test fun `editing never reads the title line`() {
        val form = edit(draft(title = "Zahnarzt")).type("Zahnarzt Dienstag")
        assertEquals("Zahnarzt Dienstag", form.toDraft(isNew = false).title)
        assertEquals(setOf(DraftField.TITLE), changedFields(draft(title = "Zahnarzt"), form.toDraft(isNew = false)))
    }

    @Test fun `an unchanged form gives back the same draft`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val drafts = listOf(
            EventDraft(7, " Title ", "Place", "Text", timed("2026-12-22T15:07", "2026-12-23T00:00"), tokyo, "FREQ=WEEKLY;INTERVAL=2", listOf(7, 9), 3),
            draft(rule = "FREQ=WEEKLY;WKST=MO;BYDAY=TU;UNTIL=20270105T140000Z"),
            draft(allDay("2026-12-22", "2026-12-24"), zone = ZoneOffset.UTC, rule = "FREQ=YEARLY"),
        )
        for (draft in drafts) {
            val form = edit(draft, ZoneId.of("America/New_York"))
            assertEquals(draft, form.toDraft(isNew = false))
            assertFalse(form.isChanged)
        }
    }

    @Test fun `a series is shown with its rule`() {
        val until = edit(draft(rule = "FREQ=WEEKLY;BYDAY=TU;UNTIL=20270105T140000Z"))
        assertEquals(SimpleRule(Frequency.WEEKLY, RepeatEnd.On(d("2027-01-05"))), until.repeat)
        val special = edit(draft(rule = "FREQ=WEEKLY;INTERVAL=2"))
        assertEquals(null to "FREQ=WEEKLY;INTERVAL=2", special.repeat to special.specialRule)
        assertEquals("FREQ=DAILY", special.withRepeat(SimpleRule(Frequency.DAILY)).toDraft(isNew = false).rule)
        assertEquals(null, special.withRepeat(null).toDraft(isNew = false).rule)
    }

    @Test fun `a foreign time zone stays with the event`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val form = edit(draft(zone = tokyo))
        assertEquals("2026-12-22 15:00 – 2026-12-22 16:00", form.times())
        val draft = form.withBegin(today, LocalTime.of(17, 0)).toDraft(isNew = false)
        assertEquals(tokyo, draft.zone)
        assertEquals(timed("2026-12-22T17:00", "2026-12-22T18:00"), draft.span)
    }

    @Test fun `a moved series saved as a new event follows its new day`() {
        val form = edit(draft(rule = "FREQ=WEEKLY;BYDAY=TU;COUNT=3")).withBegin(d("2026-12-23"), LocalTime.of(15, 0))
        assertEquals("FREQ=WEEKLY;BYDAY=TU;COUNT=3", form.toDraft(isNew = false).rule)
        assertEquals("FREQ=WEEKLY;COUNT=3", form.toDraft(isNew = true).rule)
    }

    @Test fun `the title of another app is not read`() {
        val prefilled = draft(timed("2027-01-04T09:00", "2027-01-04T10:00"), title = "Sync Friday", rule = "FREQ=WEEKLY")
        val form = new(prefilled = prefilled)
        assertEquals(prefilled, form.toDraft(isNew = true))
        assertEquals("Sync Friday 5 pm", form.type("Sync Friday 5 pm").toDraft(isNew = true).title)
    }

    @Test fun `changes are noticed`() {
        assertFalse(new().isChanged)
        assertTrue(new().type("A").isChanged)
        assertTrue(new().withAllDay(true).isChanged)
        assertTrue(edit(draft()).withRepeat(SimpleRule(Frequency.DAILY)).isChanged)
    }
}
