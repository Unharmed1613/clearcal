package eu.clearcal.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** An open to-do with a due date from a task app. It is never an event. */
data class Task(
    val id: Long,
    val title: String,
    val due: LocalDate,
    val time: LocalTime?,
    val color: Int,
    /** The due value as the task app gave it, sent back on checking off. */
    val seenDue: Long,
)

/** A day of the agenda. */
data class AgendaDay(val day: LocalDate, val tasks: List<Task>, val occurrences: List<Occurrence>) {
    /** Entries in the list: the heading and its rows, or the one row that says there is nothing. */
    val items get() = 1 + maxOf(1, tasks.size + occurrences.size)
}

/** Overdue tasks stand under [from]. */
fun agendaDays(
    occurrences: Map<LocalDate, List<Occurrence>>, tasks: List<Task>, from: LocalDate, to: LocalDate, showEmpty: Boolean,
): List<AgendaDay> {
    val due = tasks.sortedWith(compareBy<Task> { it.due }.thenBy(nullsFirst()) { it.time }.thenBy { it.title })
        .filter { it.due <= to }.groupBy { maxOf(it.due, from) }
    val days = if (showEmpty) generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()
    else (occurrences.keys + due.keys).sorted()
    return days.map { AgendaDay(it, due[it].orEmpty(), occurrences[it].orEmpty()) }
}

/** The day and time a task is due here. A day without a time comes as midnight in UTC, as OpenTasks has it. */
fun dueOf(millis: Long, isAllDay: Boolean, zone: ZoneId): Pair<LocalDate, LocalTime?> {
    val moment = Instant.ofEpochMilli(millis).atZone(if (isAllDay) ZoneOffset.UTC else zone)
    return moment.toLocalDate() to if (isAllDay) null else moment.toLocalTime()
}
