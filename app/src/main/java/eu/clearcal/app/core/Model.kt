package eu.clearcal.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TreeMap

data class PhoneCalendar(
    val id: Long,
    val name: String,
    val accountName: String,
    val accountType: String,
    val color: Int,
    val visibleInSystem: Boolean,
)

sealed interface Span {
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
