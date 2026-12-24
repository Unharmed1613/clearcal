package eu.clearcal.app.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** An occurrence with its reminders in minutes. */
data class ReminderSource(val occurrence: Occurrence, val minutes: List<Int>)

private val SHORTEST = Duration.ofMinutes(15)

/** All-day: before the local midnight of the first day. */
fun reminderTime(span: Span, minutes: Int, zone: ZoneId): Instant {
    if (span is Span.Timed) return span.begin.minus(Duration.ofMinutes(minutes.toLong()))
    // On the clock, so that 9:00 stays 9:00 when the clocks change that night.
    return span.days(zone).start.atStartOfDay().minusMinutes(minutes.toLong()).atZone(zone).toInstant()
}

/** An event without duration counts for a moment, or a reminder at its start would always come too late. */
private fun Span.isOver(now: Instant, zone: ZoneId): Boolean = when (this) {
    is Span.AllDay -> now >= last.plusDays(1).atStartOfDay(zone).toInstant()
    is Span.Timed -> now >= if (end > begin) end else begin.plus(SHORTEST)
}

/** Reminder time after [checked] and up to [now], event not over; one entry per occurrence. */
fun dueReminders(sources: List<ReminderSource>, checked: Instant, now: Instant, zone: ZoneId): List<Occurrence> =
    sources.filter { source ->
        val span = source.occurrence.span
        !span.isOver(now, zone) && source.minutes.any { val time = reminderTime(span, it, zone); time > checked && time <= now }
    }.map { it.occurrence }.sortedBy { reminderTime(it.span, 0, zone) }
