package eu.clearcal.app.core

import java.io.Serializable
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** What the user changed by hand; the title line and the defaults leave it alone. */
enum class FormField { TIME, CALENDAR, REPEAT, REMINDERS, LOCATION, DESCRIPTION, COLOR }

/** The characters [first] to [last] of the title line. An IntRange could not be kept when Android ends the process. */
data class Mark(val first: Int, val last: Int) : Serializable {
    val range: IntRange get() = first..last
}

/** How the title line is read. */
data class TitleReading(val firstDayOfWeek: DayOfWeek, val languages: Set<QuickLanguage>)

/** What a new event has as long as nothing is typed or chosen. */
data class FormDefaults(
    val firstDay: LocalDate, val lastDay: LocalDate, val begin: LocalTime, val end: LocalTime, val allDay: Boolean,
    val timedReminder: Int?, val allDayReminder: Int?,
) : Serializable

/** Days and times are shown in [phoneZone]; [zone] is the one stored with a timed event. */
data class FormState(
    val text: String,
    val ignored: Set<String>,
    val touched: Set<FormField>,
    val allDay: Boolean,
    val firstDay: LocalDate,
    /** Inclusive. */
    val lastDay: LocalDate,
    val begin: LocalTime,
    val end: LocalTime,
    val zone: ZoneId,
    val phoneZone: ZoneId,
    val calendarId: Long,
    val repeat: SimpleRule?,
    /** A rule the form cannot show, kept until another repetition is chosen. */
    val specialRule: String?,
    val reminders: List<Int>,
    val location: String,
    val description: String,
    val color: Int?,
    /** Parts of [text] that were read as day or time and are left out of the title. */
    val marks: List<Mark>,
    /** The recognized phrases at the moment the time was changed by hand; later ones are only text. */
    val settled: Set<String>?,
    val defaults: FormDefaults,
    /** The stored or handed over event. Its title is never read for a day or time. */
    val original: EventDraft?,
    val isEdit: Boolean,
) : Serializable

fun newForm(
    day: LocalDate, now: LocalDateTime, zone: ZoneId, calendarId: Long, timedReminder: Int?, allDayReminder: Int?, prefilled: EventDraft? = null,
): FormState {
    val begin = nextHour(now).let { if (day == now.toLocalDate()) it else day.atTime(it.toLocalTime()) }
    val end = begin.plusHours(1)
    val defaults = FormDefaults(
        begin.toLocalDate(), end.toLocalDate(), begin.toLocalTime(), end.toLocalTime(), allDay = false, timedReminder, allDayReminder,
    )
    val empty = FormState(
        text = "", ignored = emptySet(), touched = emptySet(), allDay = false, firstDay = defaults.firstDay, lastDay = defaults.lastDay,
        begin = defaults.begin, end = defaults.end, zone = zone, phoneZone = zone, calendarId = calendarId, repeat = null, specialRule = null,
        reminders = listOfNotNull(timedReminder), location = "", description = "", color = null, marks = emptyList(), settled = null,
        defaults = defaults, original = null, isEdit = false,
    )
    return if (prefilled == null) empty else empty.filledWith(prefilled)
}

fun editForm(details: EventDetails, phoneZone: ZoneId, now: LocalDateTime): FormState =
    newForm(now.toLocalDate(), now, phoneZone, details.draft.calendarId, null, null, details.draft).copy(isEdit = true)

private fun nextHour(now: LocalDateTime) = now.truncatedTo(ChronoUnit.HOURS).plusHours(1)

private fun FormState.filledWith(draft: EventDraft): FormState {
    val simple = draft.rule?.let { parseSimpleRule(it, draft.span.days(draft.zone).start, draft.zone) }
    val filled = copy(
        text = draft.title, zone = draft.zone, calendarId = draft.calendarId, repeat = simple,
        specialRule = draft.rule.takeIf { simple == null }, reminders = draft.reminders, location = draft.location,
        description = draft.description, color = draft.color, original = draft,
    )
    return when (val span = draft.span) {
        is Span.AllDay -> filled.copy(allDay = true, firstDay = span.first, lastDay = span.last)
        is Span.Timed -> {
            val from = span.begin.atZone(phoneZone)
            val to = span.end.atZone(phoneZone)
            filled.copy(
                allDay = false, firstDay = from.toLocalDate(), lastDay = to.toLocalDate(), begin = from.toLocalTime(), end = to.toLocalTime(),
            )
        }
    }
}

/** Reads the title line of a new event for a day and a time. */
fun FormState.withText(text: String, now: LocalDateTime, reading: TitleReading): FormState = copy(text = text).read(now, reading)

/** Undoes the recognition of a marked phrase: it stays in the title. */
fun FormState.withoutMark(mark: Mark, now: LocalDateTime, reading: TitleReading): FormState =
    copy(ignored = ignored + phrase(mark)).read(now, reading)

private fun FormState.phrase(mark: Mark) = text.substring(mark.range).lowercase()

private fun FormState.read(now: LocalDateTime, reading: TitleReading): FormState {
    if (original != null) return this
    val entry = parseQuickEntry(text, now, selectedDay(now), reading.firstDayOfWeek, reading.languages, ignored)
    val marks = entry.marks.map { Mark(it.first, it.last) }
    if (settled != null) return copy(marks = marks.filter { phrase(it) in settled })
    val start = entry.start
    val time = when {
        entry.day == null -> copy(
            allDay = defaults.allDay, firstDay = defaults.firstDay, lastDay = defaults.lastDay, begin = defaults.begin, end = defaults.end,
        )
        start == null -> copy(allDay = true, firstDay = entry.day, lastDay = entry.day, begin = defaults.begin, end = defaults.end)
        else -> copy(allDay = false, firstDay = entry.day, lastDay = entry.endDay ?: entry.day, begin = start, end = entry.end!!)
    }
    return time.copy(marks = marks).withDefaultReminder()
}

/** Shortly before midnight the start value for today is already tomorrow. */
private fun FormState.selectedDay(now: LocalDateTime): LocalDate =
    if (defaults.firstDay == nextHour(now).toLocalDate()) now.toLocalDate() else defaults.firstDay

private fun FormState.withDefaultReminder(): FormState =
    if (FormField.REMINDERS in touched || original != null) this
    else copy(reminders = listOfNotNull(if (allDay) defaults.allDayReminder else defaults.timedReminder))

private fun FormState.touchTime(): FormState =
    copy(touched = touched + FormField.TIME, settled = settled ?: marks.map(::phrase).toSet())

fun FormState.withAllDay(allDay: Boolean): FormState {
    val switched = touchTime().copy(allDay = allDay).withDefaultReminder()
    // An all-day event of one day may have an end before its begin on the clock.
    return if (!allDay && switched.endsBeforeBegin) switched.withEndAfter(Duration.ofHours(1)) else switched
}

/** The end moves along. */
fun FormState.withBegin(day: LocalDate, time: LocalTime): FormState {
    val moved = touchTime().copy(firstDay = day, begin = time)
    if (allDay) return moved.copy(lastDay = lastDay.plusDays(ChronoUnit.DAYS.between(firstDay, day)))
    return moved.withEndAfter(maxOf(Duration.ZERO, Duration.between(firstDay.atTime(begin), lastDay.atTime(end))))
}

private fun FormState.withEndAfter(length: Duration): FormState {
    val end = firstDay.atTime(begin).plus(length)
    return copy(lastDay = end.toLocalDate(), end = end.toLocalTime())
}

fun FormState.withEnd(day: LocalDate, time: LocalTime): FormState = touchTime().copy(lastDay = day, end = time)

/** Not every calendar takes as many reminders. */
fun FormState.withCalendar(calendar: PhoneCalendar): FormState =
    copy(calendarId = calendar.id, reminders = reminders.take(calendar.maxReminders), touched = touched + FormField.CALENDAR)

fun FormState.withLocation(location: String): FormState = copy(location = location, touched = touched + FormField.LOCATION)

fun FormState.withDescription(description: String): FormState = copy(description = description, touched = touched + FormField.DESCRIPTION)

/** null: the color of the calendar. */
fun FormState.withColor(color: Int?): FormState = copy(color = color, touched = touched + FormField.COLOR)

fun FormState.withRepeat(rule: SimpleRule?): FormState = copy(repeat = rule, specialRule = null, touched = touched + FormField.REPEAT)

fun FormState.withReminders(minutes: List<Int>): FormState =
    copy(reminders = minutes.distinct().sorted(), touched = touched + FormField.REMINDERS)

val FormState.endsBeforeBegin: Boolean
    get() = if (allDay) lastDay < firstDay else lastDay.atTime(end) < firstDay.atTime(begin)

val FormState.repeatEndsBeforeBegin: Boolean
    get() = FormField.REPEAT in touched && (repeat?.end as? RepeatEnd.On)?.let { it.last < firstDay } == true

/** Whether leaving the form would lose something. */
val FormState.isChanged: Boolean
    get() = touched.isNotEmpty() || if (original != null) text != original.title else text.isNotBlank()

/** [isNew] false: a rule nobody touched is handed back as it was, the store moves it along with the series. */
fun FormState.toDraft(isNew: Boolean): EventDraft {
    val keepsTime = original != null && FormField.TIME !in touched
    val span = when {
        keepsTime -> original.span
        allDay -> Span.AllDay(firstDay, lastDay)
        else -> Span.Timed(firstDay.atTime(begin).atZone(phoneZone).toInstant(), lastDay.atTime(end).atZone(phoneZone).toInstant())
    }
    val zone = when {
        keepsTime -> original.zone
        allDay -> if (original?.span is Span.AllDay) original.zone else ZoneOffset.UTC
        original?.span is Span.AllDay -> phoneZone
        else -> zone
    }
    val rule = when {
        FormField.REPEAT in touched -> repeat?.toRule(allDay, if (span is Span.Timed) span.begin.atZone(zone) else firstDay.atStartOfDay(zone))
        original?.rule != null && isNew && !keepsTime -> movedRule(original.rule, original.span, span, if (allDay) original.zone else zone)
        else -> original?.rule
    }
    val title = if (original != null) text else textWithout(text, marks.map { it.range })
    return EventDraft(calendarId, title, location, description, span, zone, rule, reminders, color)
}
