package eu.clearcal.app.core

import eu.clearcal.app.core.QuickLanguage.ENGLISH
import eu.clearcal.app.core.QuickLanguage.GERMAN
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class QuickEntryTest {
    private val now = LocalDateTime.parse("2026-12-22T14:00")   // a Tuesday

    private fun parse(
        text: String, now: LocalDateTime = this.now, selected: LocalDate = now.toLocalDate(),
        languages: Set<QuickLanguage> = setOf(ENGLISH, GERMAN), ignored: Set<String> = emptySet(),
    ) = parseQuickEntry(text, now, selected, DayOfWeek.MONDAY, languages, ignored)

    /** "title | day | begin–end | last day" without the missing parts. */
    private fun QuickEntry.short() =
        listOfNotNull(title, day, start?.let { "$it–$end" }, endDay).joinToString(" | ")

    private fun check(expected: String, text: String) = assertEquals(expected, parse(text).short())

    @Test fun `weekday and hour`() = check("Zahnarzt | 2026-12-29 | 15:00–16:00", "Zahnarzt Dienstag 15 Uhr")
    @Test fun `weekday and time with fillers`() = check("Zahnarzt | 2026-12-25 | 15:30–16:30", "Zahnarzt am Freitag um 15:30")
    @Test fun `next weekday in German`() = check("Zahnarzt | 2027-01-01", "Zahnarzt nächsten Freitag")
    @Test fun `next weekday in English`() = check("dentist | 2027-01-01", "dentist next friday")
    @Test fun `a time still to come is today`() = check("Anruf | 2026-12-22 | 16:00–17:00", "Anruf 16 Uhr")
    @Test fun `a time that has passed is tomorrow`() = check("Anruf | 2026-12-23 | 09:00–10:00", "Anruf 9 Uhr")
    @Test fun `only a time stays on the selected day`() = assertEquals(
        "Anruf | 2026-12-30 | 16:00–17:00", parse("Anruf 16 Uhr", selected = d("2026-12-30")).short(),
    )
    @Test fun `tomorrow with a range`() = check("Meeting | 2026-12-23 | 15:00–17:00", "Meeting morgen 15 bis 17 Uhr")
    @Test fun `the day after tomorrow with a dash`() = check("Meeting | 2026-12-24 | 09:00–10:30", "Meeting übermorgen 9-10:30 Uhr")
    @Test fun `pm`() = check("Lunch | 2026-12-25 | 13:00–14:00", "Lunch Friday 1pm")
    @Test fun `a range in the morning`() = check("Call | 2026-12-23 | 09:00–11:00", "Call tomorrow from 9 to 11 am")
    @Test fun `a passed date means next year`() = check("Urlaub | 2027-02-03", "Urlaub 3.2.")
    @Test fun `a German month with a year`() = check("Urlaub | 2028-02-03", "Urlaub 3. Februar 2028")
    @Test fun `an English month`() = check("Trip | 2027-02-03", "Trip Feb 3")
    @Test fun `weekday and date belong together`() = check("Essen | 2026-12-25 | 18:00–19:00", "Essen Freitag 25.12. 18 Uhr")
    @Test fun `a range past midnight`() = check("Party | 2026-12-22 | 23:00–01:00 | 2026-12-23", "Party 23 bis 1 Uhr")
    @Test fun `a tapped mark stays in the title`() =
        assertEquals("Sonntag kaufen", parse("Sonntag kaufen", ignored = setOf("sonntag")).short())
    @Test fun `only a time leaves no title`() = check(" | 2026-12-22 | 15:00–16:00", "15 Uhr")

    @Test fun `ordinary words and numbers are no dates`() {
        val texts = listOf(
            "Raum 15 putzen", "Guten Morgen Runde", "Version 3.2 testen", "Kapitel 31.2. lesen", "25 Uhr", "May call", "Sonntagsbrunch",
            "Raum 9 am Flughafen", "Version 1.2.3", "Milch 2/3", "12:75", "Am Morgen laufen", "Do it", "Punkt 24 Uhr",
        )
        for (text in texts) assertEquals(QuickEntry(text, null, null, null, null, emptyList()), parse(text))
    }

    @Test fun `only the given languages count`() {
        assertEquals("Zahnarzt Dienstag", parse("Zahnarzt Dienstag", languages = setOf(ENGLISH)).short())
        assertEquals("Lunch Friday", parse("Lunch Friday", languages = setOf(GERMAN)).short())
        assertEquals("Meet Bob | 2026-12-23 | 09:00–10:00", parse("Meet 9 am Bob", languages = setOf(ENGLISH)).short())
    }

    @Test fun `more ways to write it`() {
        check("Dentist | 2027-02-03 | 14:30–15:30", "Dentist 3rd of February at 2:30 p.m.")
        check("Dentist | 2028-02-03", "Dentist February 3, 2028")
        check("Arzt | 2026-12-24 | 09:15–10:15", "Arzt 24.12.26 um 9.15 Uhr")
        check("Arzt | 2026-12-29 | 08:00–09:00", "Arzt, Dienstag um 8")
        check("Lunch | 2026-12-23 | 11:00–13:00", "Lunch tomorrow 11 to 1 pm")
        check("Kino | 2026-12-22 | 22:00–00:00 | 2026-12-23", "Kino 22 bis 24 Uhr")
        check("Kino | 2026-12-22 | 23:30–00:30 | 2026-12-23", "Kino heute 23:30")
        check("Leap | 2028-02-29", "Leap 29.2.")
    }

    @Test fun `the first date and the first time count`() =
        check("A Freitag oder 17 Uhr | 2026-12-23 | 15:00–16:00", "A morgen 15 Uhr Freitag oder 17 Uhr")

    @Test fun `a dash before a count is no range`() = check("Essen - 3 Personen | 2026-12-22 | 18:00–19:00", "Essen 18 Uhr - 3 Personen")

    @Test fun `an ignored phrase does not come back in parts`() {
        assertEquals("Essen Freitag 25.12.", parse("Essen Freitag 25.12.", ignored = setOf("freitag 25.12.")).short())
        assertEquals("Essen Freitag | 2026-12-25", parse("Essen Freitag 25.12.", ignored = setOf("freitag")).short())
    }

    @Test fun `marks cover exactly the recognized text`() {
        val text = "Zahnarzt am Freitag um 15:30 in Berlin"
        val entry = parse(text)
        assertEquals(listOf("am Freitag", "um 15:30"), entry.marks.map { text.substring(it) })
        assertEquals("Zahnarzt in Berlin", entry.title)
    }

    @Test fun `now at half past eleven on New Year's Eve, 9 o'clock is 1 January`() =
        assertEquals("Anruf | 2027-01-01 | 09:00–10:00", parse("Anruf 9 Uhr", now = LocalDateTime.parse("2026-12-31T23:30")).short())

    @Test fun `next week follows the first day of the week`() = assertEquals(
        d("2026-12-27"),
        parseQuickEntry("Run next Sunday", now, now.toLocalDate(), DayOfWeek.SUNDAY, setOf(ENGLISH)).day,
    )
}
