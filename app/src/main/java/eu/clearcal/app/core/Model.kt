package eu.clearcal.app.core

import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TreeMap
import kotlin.math.pow

data class PhoneCalendar(
    val id: Long,
    val name: String,
    val accountName: String,
    val accountType: String,
    val color: Int,
    val visibleInSystem: Boolean,
    val writable: Boolean = true,
    val maxReminders: Int = 5,
)

sealed interface Span : Serializable {
    /** [last] is inclusive. */
    data class AllDay(val first: LocalDate, val last: LocalDate) : Span

    data class Timed(val begin: Instant, val end: Instant) : Span
}

data class Occurrence(
    val eventId: Long,
    val calendarId: Long,
    val title: String,
    val location: String,
    val color: Int,
    val calendarColor: Int,
    val span: Span,
    /** Set for an occurrence of a series that was changed on its own. */
    val seriesId: Long? = null,
)

/** All-day values are read in UTC, as Android stores them. An end before the begin counts as no duration. */
fun spanOf(beginMillis: Long, endMillis: Long, allDay: Boolean): Span {
    val begin = Instant.ofEpochMilli(beginMillis)
    val end = maxOf(begin, Instant.ofEpochMilli(endMillis))
    if (!allDay) return Span.Timed(begin, end)
    val days = daysBetween(begin, end, ZoneOffset.UTC)
    return Span.AllDay(days.start, days.endInclusive)
}

fun Span.days(zone: ZoneId): ClosedRange<LocalDate> = when (this) {
    is Span.AllDay -> first..last
    is Span.Timed -> daysBetween(begin, end, zone)
}

/** All-day: midnight UTC of the first day, as Android stores it. */
val Span.beginInstant: Instant
    get() = when (this) {
        is Span.AllDay -> first.atStartOfDay(ZoneOffset.UTC).toInstant()
        is Span.Timed -> begin
    }

/** An end at midnight does not touch the next day. */
private fun daysBetween(begin: Instant, end: Instant, zone: ZoneId): ClosedRange<LocalDate> {
    val first = begin.atZone(zone).toLocalDate()
    val last = if (end > begin) end.minusNanos(1).atZone(zone).toLocalDate() else first
    return first..maxOf(first, last)
}

private val dayOrder = compareBy<Occurrence> { it.span is Span.Timed }
    .thenBy { (it.span as? Span.Timed)?.begin ?: Instant.MIN }
    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }

/** The occurrences of every day from [from] to [to], in day order. Days without any are missing. */
fun groupByDay(
    occurrences: List<Occurrence>, from: LocalDate, to: LocalDate, zone: ZoneId,
): Map<LocalDate, List<Occurrence>> {
    val byDay = TreeMap<LocalDate, MutableList<Occurrence>>()
    for (occurrence in occurrences.sortedWith(dayOrder)) {
        val days = occurrence.span.days(zone)
        var day = maxOf(days.start, from)
        while (day <= minOf(days.endInclusive, to)) {
            byDay.getOrPut(day) { mutableListOf() } += occurrence
            day = day.plusDays(1)
        }
    }
    return byDay
}

/** The colors of the first three calendars that have something on this day. */
fun calendarDots(day: List<Occurrence>): List<Int> = day.distinctBy { it.calendarId }.take(3).map { it.calendarColor }

/** What to show as the time of an occurrence on one of its days. */
sealed interface DayTime {
    data object WholeDay : DayTime
    data class Range(val begin: LocalTime, val end: LocalTime) : DayTime

    /** First of several days, or an event without duration. */
    data class From(val begin: LocalTime) : DayTime

    /** Last of several days. */
    data class Until(val end: LocalTime) : DayTime
}

fun Span.timeOn(day: LocalDate, zone: ZoneId): DayTime {
    if (this !is Span.Timed) return DayTime.WholeDay
    val days = days(zone)
    val from = begin.atZone(zone).toLocalTime()
    val until = end.atZone(zone).toLocalTime()
    return when {
        begin == end -> DayTime.From(from)
        days.start == days.endInclusive -> DayTime.Range(from, until)
        day == days.start -> DayTime.From(from)
        day == days.endInclusive && until != LocalTime.MIDNIGHT -> DayTime.Until(until)
        else -> DayTime.WholeDay
    }
}

/** Black or white, whichever has more contrast on [background] (WCAG relative luminance). */
fun textOn(background: Int): Int {
    fun channel(shift: Int): Double {
        val c = (background shr shift and 0xFF) / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    val luminance = 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    val onWhite = 1.05 / (luminance + 0.05)
    val onBlack = (luminance + 0.05) / 0.05
    return if (onBlack >= onWhite) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
}
