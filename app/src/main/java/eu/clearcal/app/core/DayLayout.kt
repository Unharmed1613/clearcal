package eu.clearcal.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val MINUTES_PER_DAY = 24 * 60
private const val MIN_MINUTES = 30

/** Minutes are clock time on the day, 0 to 1440. */
data class Placed(val occurrence: Occurrence, val startMinute: Int, val endMinute: Int, val column: Int, val columns: Int)

/** Places the timed occurrences of [day]. Those that overlap, directly or through others, share the width. */
fun layoutDay(occurrences: List<Occurrence>, day: LocalDate, zone: ZoneId): List<Placed> {
    val sorted = occurrences
        .filter { it.span is Span.Timed && day in it.span.days(zone) }
        .map { it to minutesOn(it.span as Span.Timed, day, zone) }
        .sortedWith(compareBy({ it.second.first }, { -it.second.last }))

    val placed = mutableListOf<Placed>()
    val group = mutableListOf<Placed>()
    val columnEnds = mutableListOf<Int>()
    fun closeGroup() {
        group.mapTo(placed) { it.copy(columns = columnEnds.size) }
        group.clear()
        columnEnds.clear()
    }
    for ((occurrence, minutes) in sorted) {
        val (start, end) = minutes.first to minutes.last
        if (columnEnds.all { it <= start }) closeGroup()
        val free = columnEnds.indexOfFirst { it <= start }
        val column = if (free >= 0) free else columnEnds.size
        if (free >= 0) columnEnds[free] = end else columnEnds += end
        group += Placed(occurrence, start, end, column, columns = 1)
    }
    closeGroup()
    return placed
}

/** Start and end on the clock, cut at midnight and at least [MIN_MINUTES] apart, also when the clock was set back. */
private fun minutesOn(span: Span.Timed, day: LocalDate, zone: ZoneId): IntRange {
    fun minute(time: Instant): Int {
        val local = time.atZone(zone)
        return when {
            local.toLocalDate() < day -> 0
            local.toLocalDate() > day -> MINUTES_PER_DAY
            else -> local.hour * 60 + local.minute
        }
    }
    val start = minOf(minute(span.begin), MINUTES_PER_DAY - MIN_MINUTES)
    return start..maxOf(minute(span.end), start + MIN_MINUTES)
}
