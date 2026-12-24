package eu.clearcal.app.core

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class QuickLanguage { ENGLISH, GERMAN }

/**
 * What the title line says. [day] null: nothing recognized. [start] null with a day: all-day.
 * [endDay] is set when a time range passes midnight. [marks] are the recognized parts of the text.
 */
data class QuickEntry(
    val title: String,
    val day: LocalDate?,
    val start: LocalTime?,
    val end: LocalTime?,
    val endDay: LocalDate?,
    val marks: List<IntRange>,
)

/** The words of one language. Weekdays only in full: "Do", "Sun" and "Fr" too often mean something else. */
private class Words(
    val weekdays: List<String>, val months: List<String>, val next: String, val relative: Map<String, Long>, val fillers: String,
)

private val English = Words(
    weekdays = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"),
    months = listOf(
        "jan(?:uary)?", "feb(?:ruary)?", "mar(?:ch)?", "apr(?:il)?", "may", "june?", "july?", "aug(?:ust)?", "sept?(?:ember)?",
        "oct(?:ober)?", "nov(?:ember)?", "dec(?:ember)?",
    ),
    next = "next",
    relative = mapOf("(?:the\\s+)?day\\s+after\\s+tomorrow" to 2, "today" to 0, "tomorrow" to 1),
    fillers = "on|at|from",
)

private val German = Words(
    weekdays = listOf("montag", "dienstag", "mittwoch", "donnerstag", "freitag", "(?:samstag|sonnabend)", "sonntag"),
    months = listOf(
        "jan(?:uar)?", "feb(?:ruar)?", "mär(?:z)?", "apr(?:il)?", "mai", "juni?", "juli?", "aug(?:ust)?", "sept?(?:ember)?",
        "okt(?:ober)?", "nov(?:ember)?", "dez(?:ember)?",
    ),
    next = "nächste[nrsm]?",
    // "Guten Morgen", "am Morgen" and "heute Morgen" are times of the day.
    relative = mapOf("übermorgen" to 2, "heute" to 0, "(?<!guten\\s|am\\s|heute\\s)morgen" to 1),
    fillers = "am|um|von|ab",
)

private val QuickLanguage.words get() = if (this == QuickLanguage.GERMAN) German else English

private const val BEFORE = "(?<![\\p{L}\\p{N}.:/])"
private const val AFTER = "(?![\\p{L}\\p{N}])"

private class Found<T>(val range: IntRange, val value: T)

private class Times(val start: LocalTime, val end: LocalTime?)

/** [ignored]: phrases in lower case whose mark was tapped. */
fun parseQuickEntry(
    text: String, now: LocalDateTime, selected: LocalDate, firstDayOfWeek: DayOfWeek,
    languages: Set<QuickLanguage>, ignored: Set<String> = emptySet(),
): QuickEntry {
    val today = now.toLocalDate()
    val blocked = ignored.filter { it.isNotBlank() }.flatMap { regex(Regex.escape(it)).findAll(text).map(MatchResult::range) }
    fun <T> List<Found<T>>.first(taken: IntRange?): Found<T>? =
        filter { found -> (blocked + listOfNotNull(taken)).none { it overlaps found.range } }
            .minWithOrNull(compareBy({ it.range.first }, { -it.range.last }))

    val date = languages.flatMap { datesIn(text, it.words, today, firstDayOfWeek) }.first(taken = null)
    val time = timesIn(text, languages).first(taken = date?.range)
    if (date == null && time == null) return QuickEntry(text, null, null, null, null, emptyList())

    val marks = listOfNotNull(date?.range, time?.range).sortedBy { it.first }
    val title = textWithout(text, marks)
    if (time == null) return QuickEntry(title, date!!.value, null, null, null, marks)

    val start = time.value.start
    val end = time.value.end ?: start.plusHours(1)
    val day = when {
        date != null -> date.value
        selected != today -> selected
        start >= now.toLocalTime().truncatedTo(ChronoUnit.MINUTES) -> today
        else -> today.plusDays(1)
    }
    return QuickEntry(title, day, start, end, if (end <= start) day.plusDays(1) else null, marks)
}

/** The title that is left without the [marks]. */
fun textWithout(text: String, marks: List<IntRange>): String {
    if (marks.isEmpty()) return text.trim()
    return marks.sortedBy { it.first }.foldRight(text) { mark, rest -> rest.replaceRange(mark, " ") }
        .replace(Regex("\\s+"), " ").trim { it in " ,;" }
}

private infix fun IntRange.overlaps(other: IntRange) = first <= other.last && other.first <= last

/** Whole words only, upper and lower case alike. */
private fun regex(pattern: String) = Regex("(?iu)$BEFORE(?:$pattern)$AFTER")

private fun datesIn(text: String, words: Words, today: LocalDate, firstDayOfWeek: DayOfWeek): List<Found<LocalDate>> {
    val filler = "(?:(?:${words.fillers})\\s+)?"
    val weekday = words.weekdays.joinToString("|")
    val month = words.months.joinToString("|")
    val found = mutableListOf<Found<LocalDate>>()
    fun find(pattern: String, day: (List<String>) -> LocalDate?) {
        for (match in regex(filler + pattern).findAll(text)) day(match.groupValues)?.let { found += Found(match.range, it) }
    }

    for ((phrase, days) in words.relative) find(phrase) { today.plusDays(days) }
    words.weekdays.forEachIndexed { index, name ->
        val day = DayOfWeek.of(index + 1)
        find(name) { today.with(TemporalAdjusters.next(day)) }
        find("${words.next}\\s+$name") {
            today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).plusWeeks(1).with(TemporalAdjusters.nextOrSame(day))
        }
    }
    // A weekday right before a date belongs to it, and the date counts.
    for (before in listOf("", "(?:$weekday),?\\s+(?:den\\s+)?$filler")) {
        fun month(name: String) = words.months.indexOfFirst { Regex("(?iu)$it").matches(name) } + 1
        if (words === German) {
            find("$before(\\d{1,2})\\.\\s?(\\d{1,2})\\.(\\d{4}|\\d{2})?") { (_, d, m, y) -> dateOf(d.toInt(), m.toInt(), y, today) }
            find("$before(\\d{1,2})\\.?\\s+($month)\\.?(?:\\s+(\\d{4}))?") { (_, d, m, y) -> dateOf(d.toInt(), month(m), y, today) }
        } else {
            find("$before(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?($month)(?:,?\\s+(\\d{4}))?") { (_, d, m, y) ->
                dateOf(d.toInt(), month(m), y, today)
            }
            find("$before($month)\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s+(\\d{4}))?") { (_, m, d, y) ->
                dateOf(d.toInt(), month(m), y, today)
            }
        }
    }
    return found
}

/** Without a year it is the next time this date comes. null if there is no such date. */
private fun dateOf(day: Int, month: Int, year: String, today: LocalDate): LocalDate? {
    fun date(year: Int) = try {
        LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
        null
    }
    if (year.isNotEmpty()) return date(if (year.length == 2) 2000 + year.toInt() else year.toInt())
    // Up to eight years, for 29 February.
    return (0..8).firstNotNullOfOrNull { ahead -> date(today.year + ahead)?.takeIf { it >= today } }
}

/** One time as typed. [mark] is "uhr", "am", "pm" or empty. */
private class Clock(val hour: Int, val minute: Int, val separator: String, val mark: String) {
    /** A dot between hour and minute only counts with "Uhr". */
    val isTime get() = mark.isNotEmpty() || separator == ":"

    fun toTime(mark: String, isEnd: Boolean): LocalTime? {
        if (separator == "." && mark != "uhr" || minute > 59) return null
        val hour = when (mark) {
            "am", "pm" -> if (hour in 1..12) hour % 12 + (if (mark == "pm") 12 else 0) else return null
            else -> if (isEnd && hour == 24 && minute == 0) 0 else hour
        }
        return if (hour <= 23) LocalTime.of(hour, minute) else null
    }
}

private fun timesIn(text: String, languages: Set<QuickLanguage>): List<Found<Times>> {
    val german = QuickLanguage.GERMAN in languages
    val english = QuickLanguage.ENGLISH in languages
    // In German "am" before a word is "on the": "Raum 9 am Flughafen".
    val am = if (german) "a\\.m\\.|(?<=\\d)am|am(?!\\s+[\\p{L}\\p{N}])" else "a\\.?m\\.?"
    val marks = listOfNotNull("uhr".takeIf { german }, "$am|p\\.?m\\.?".takeIf { english }).joinToString("|")
    val clock = "(\\d{1,2})(?:([:.])(\\d{2}))?(?:\\s*($marks))?"
    val filler = "(?:(${languages.joinToString("|") { it.words.fillers }})\\s+)?"
    val to = listOfNotNull("bis".takeIf { german }, "to|until|till".takeIf { english }).joinToString("|")

    fun clockOf(groups: List<String>, from: Int) = Clock(
        groups[from].toInt(), groups[from + 2].ifEmpty { "0" }.toInt(), groups[from + 1], groups[from + 3].lowercase().replace(".", ""),
    )

    val ranges = regex("$filler$clock\\s*(-|–|$to)\\s*$clock").findAll(text).mapNotNull { match ->
        val groups = match.groupValues
        val first = clockOf(groups, 2)
        val second = clockOf(groups, 7)
        val isWord = groups[6].first().isLetter()
        val isTime = first.isTime || second.isTime || groups[1].equals("um", ignoreCase = true)
        // "18 Uhr - 3 Personen": a dash alone does not make a number a time.
        if (!isTime || !second.isTime && !isWord) return@mapNotNull null
        val end = second.toTime(second.mark.ifEmpty { first.mark }, isEnd = true) ?: return@mapNotNull null
        val start = if (first.mark.isEmpty() && second.mark in setOf("am", "pm")) {
            // "9 to 11 am", but "11 to 1 pm" begins in the morning.
            val same = first.toTime(second.mark, isEnd = false)
            if (same != null && same < end) same else first.toTime(if (second.mark == "pm") "am" else "pm", isEnd = false)
        } else {
            first.toTime(first.mark.ifEmpty { second.mark }, isEnd = false)
        }
        if (start == null || start == end) null else Found(match.range, Times(start, end))
    }
    val single = regex("$filler$clock").findAll(text).mapNotNull { match ->
        val first = clockOf(match.groupValues, 2)
        if (!first.isTime && !match.groupValues[1].equals("um", ignoreCase = true)) return@mapNotNull null
        first.toTime(first.mark, isEnd = false)?.let { Found(match.range, Times(it, null)) }
    }
    return (ranges + single).toList()
}
