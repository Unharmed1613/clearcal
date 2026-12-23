package eu.clearcal.app.core

import java.io.Serializable
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class Frequency { DAILY, WEEKLY, MONTHLY, YEARLY }

sealed interface RepeatEnd : Serializable {
    data object Never : RepeatEnd {
        private fun readResolve(): Any = Never
    }

    /** [last] is inclusive. */
    data class On(val last: LocalDate) : RepeatEnd
    data class After(val count: Int) : RepeatEnd
}

data class SimpleRule(val frequency: Frequency, val end: RepeatEnd = RepeatEnd.Never) : Serializable

/** The parts of a rule in their order, so that unknown ones survive. null if it is no rule. */
private fun partsOf(rule: String): List<Pair<String, String>>? {
    val parts = rule.trim().replaceFirst(Regex("^RRULE:", RegexOption.IGNORE_CASE), "").split(';').filter { it.isNotBlank() }.map {
        val (name, value) = it.split('=', limit = 2).takeIf { pair -> pair.size == 2 } ?: return null
        name.trim().uppercase() to value.trim()
    }
    return parts.takeIf { it.isNotEmpty() && it.distinctBy(Pair<String, String>::first).size == it.size }
}

private fun List<Pair<String, String>>.asRule() = joinToString(";") { (name, value) -> "$name=$value" }

private val BasicDate = DateTimeFormatter.BASIC_ISO_DATE
private val BasicTime = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss")

/** The value of UNTIL: a date, a local time or, with Z, a time in UTC. */
private sealed interface Until {
    data class Day(val day: LocalDate) : Until
    data class Local(val time: LocalDateTime) : Until
    data class Utc(val time: Instant) : Until
}

private fun untilOf(value: String): Until? = try {
    when {
        'T' !in value -> Until.Day(LocalDate.parse(value, BasicDate))
        value.endsWith("Z") -> Until.Utc(LocalDateTime.parse(value.dropLast(1), BasicTime).toInstant(ZoneOffset.UTC))
        else -> Until.Local(LocalDateTime.parse(value, BasicTime))
    }
} catch (_: DateTimeException) {
    null
}

private fun Instant.asUntil() = BasicTime.format(atOffset(ZoneOffset.UTC)) + "Z"

/** null if the form cannot show the rule. [firstDay] is the day of an occurrence, [zone] the one of the event. */
fun parseSimpleRule(rule: String, firstDay: LocalDate, zone: ZoneId = ZoneOffset.UTC): SimpleRule? {
    val parts = partsOf(rule.uppercase())?.toMap() ?: return null
    val frequency = Frequency.entries.find { it.name == parts["FREQ"] } ?: return null
    var end: RepeatEnd = RepeatEnd.Never
    for ((name, value) in parts) {
        val fits = when (name) {
            "FREQ", "WKST" -> true
            "INTERVAL" -> value == "1"
            "BYDAY" -> frequency == Frequency.WEEKLY && value == firstDay.dayOfWeek.name.take(2)
            "BYMONTHDAY" -> frequency >= Frequency.MONTHLY && value == "${firstDay.dayOfMonth}" &&
                (frequency == Frequency.MONTHLY || "BYMONTH" in parts)
            "BYMONTH" -> frequency == Frequency.YEARLY && value == "${firstDay.monthValue}"
            "COUNT" -> value.toIntOrNull()?.takeIf { it > 0 && "UNTIL" !in parts }?.also { end = RepeatEnd.After(it) } != null
            "UNTIL" -> untilOf(value)?.also {
                end = RepeatEnd.On(
                    when (it) {
                        is Until.Day -> it.day
                        is Until.Local -> it.time.toLocalDate()
                        is Until.Utc -> it.time.atZone(zone).toLocalDate()
                    },
                )
            } != null
            else -> false
        }
        if (!fits) return null
    }
    return SimpleRule(frequency, end)
}

/** Without BYDAY and BYMONTHDAY, so that the rule follows its begin. */
fun SimpleRule.toRule(allDay: Boolean, begin: ZonedDateTime): String = "FREQ=$frequency" + when (end) {
    RepeatEnd.Never -> ""
    is RepeatEnd.After -> ";COUNT=${end.count}"
    is RepeatEnd.On ->
        if (allDay) ";UNTIL=${BasicDate.format(end.last)}"
        else ";UNTIL=${end.last.atTime(begin.toLocalTime()).atZone(begin.zone).toInstant().asUntil()}"
}

enum class SeriesScope { THIS, THIS_AND_FOLLOWING, ALL }

fun editScopes(details: EventDetails, changed: EventDraft): List<SeriesScope> {
    if (details.seriesId != null) return listOf(SeriesScope.THIS)
    if (!details.isSeries) return listOf(SeriesScope.ALL)
    val old = details.draft
    val fields = changedFields(old, changed)
    if (DraftField.CALENDAR in fields) return listOf(SeriesScope.ALL)
    if (DraftField.RULE !in fields && DraftField.TIME in fields) {
        val otherDay = old.span.firstDay(old.zone) != changed.span.firstDay(old.zone)
        val special = old.rule == null || parseSimpleRule(old.rule, old.span.firstDay(old.zone), old.zone) == null
        if (details.hasExtraDates || otherDay && special) return listOf(SeriesScope.THIS)
    }
    // From 1 May to 30 April is not a day of the month that all others could move to.
    val otherMonth = old.rule.hasMonthDay() &&
        YearMonth.from(old.span.firstDay(old.zone)) != YearMonth.from(changed.span.firstDay(old.zone))
    return SeriesScope.entries.filter {
        when (it) {
            SeriesScope.THIS -> DraftField.RULE !in fields
            SeriesScope.THIS_AND_FOLLOWING -> !details.hasGuests && !details.hasExtraDates
            SeriesScope.ALL -> !otherMonth
        }
    }.ifEmpty { listOf(SeriesScope.ALL) }
}

private fun String?.hasMonthDay() = this != null && partsOf(this).orEmpty().any { it.first == "FREQ" && it.second.uppercase() in setOf("MONTHLY", "YEARLY") }

fun deleteScopes(details: EventDetails): List<SeriesScope> = when {
    !details.isSeries -> listOf(SeriesScope.ALL)
    details.hasGuests || details.hasExtraDates -> listOf(SeriesScope.THIS, SeriesScope.ALL)
    else -> SeriesScope.entries
}

/** Whether deleting [details] with [scope] takes this occurrence along. */
fun Occurrence.isIn(details: EventDetails, scope: SeriesScope): Boolean {
    val series = details.seriesId ?: details.eventId
    return when (scope) {
        SeriesScope.THIS -> eventId == details.eventId && span.beginInstant == details.occurrenceBegin
        SeriesScope.THIS_AND_FOLLOWING ->
            (eventId == series || seriesId == series) && span.beginInstant >= (details.originalBegin ?: details.occurrenceBegin)
        SeriesScope.ALL -> eventId == series || seriesId == series
    }
}

data class RuleSplit(val before: String, val after: String)

/** [passed]: occurrences of the rule before [cut], also deleted and changed ones. */
fun splitRule(rule: String, cut: Instant, allDay: Boolean, passed: Int): RuleSplit {
    val parts = partsOf(rule).orEmpty()
    val end = if (allDay) BasicDate.format(cut.atOffset(ZoneOffset.UTC).toLocalDate().minusDays(1)) else cut.minusSeconds(1).asUntil()
    val before = parts.filter { (name, _) -> name != "COUNT" && name != "UNTIL" } + ("UNTIL" to end)
    val after = parts.map { (name, value) ->
        name to if (name == "COUNT") "${((value.toIntOrNull() ?: 1) - passed).coerceAtLeast(1)}" else value
    }
    return RuleSplit(before.asRule(), after.asRule())
}

private fun Span.firstDay(zone: ZoneId): LocalDate = days(zone).start

/** Moves the first occurrence like the edited one, in local time. [rule] is the one before the change. */
fun moveSeries(first: Span, old: Span, new: Span, zone: ZoneId, rule: String? = null): Span {
    val from = old.firstDay(zone)
    val to = new.firstDay(zone)
    val start = first.firstDay(zone)
    val isSameMonth = from != to && YearMonth.from(from) == YearMonth.from(to)
    val day = if (rule.hasMonthDay() && isSameMonth && start.dayOfMonth == from.dayOfMonth) {
        // Months are not equally long, so the day of the month counts. The rule skips those without it too.
        val step = if (partsOf(rule!!)!!.any { it.first == "FREQ" && it.second.uppercase() == "YEARLY" }) 12L else 1L
        generateSequence(YearMonth.from(start)) { it.plusMonths(step) }.first { it.isValidDay(to.dayOfMonth) }.atDay(to.dayOfMonth)
    } else {
        start.plusDays(ChronoUnit.DAYS.between(from, to))
    }
    return when (new) {
        is Span.AllDay -> Span.AllDay(day, day.plusDays(ChronoUnit.DAYS.between(new.first, new.last)))
        is Span.Timed -> {
            val begin = day.atTime(new.begin.atZone(zone).toLocalTime()).atZone(zone).toInstant()
            Span.Timed(begin, begin + Duration.between(new.begin, new.end))
        }
    }
}

/** The rule of a series moved like [old] to [new]: its end moves along, and a simple rule lets go of its old day. */
fun movedRule(rule: String, old: Span, new: Span, zone: ZoneId): String {
    val parts = partsOf(rule) ?: return rule
    val days = ChronoUnit.DAYS.between(old.firstDay(zone), new.firstDay(zone))
    val simple = parseSimpleRule(rule, old.firstDay(zone), zone) != null
    val oldTime = (old as? Span.Timed)?.begin?.atZone(zone)?.toLocalTime()
    val newTime = (new as? Span.Timed)?.begin?.atZone(zone)?.toLocalTime()

    /** The end as local time, moved by whole days and, if both are timed, by the difference on the clock. */
    fun moved(time: LocalDateTime): LocalDateTime =
        time.plusDays(days).plus(if (oldTime != null && newTime != null) Duration.between(oldTime, newTime) else Duration.ZERO)

    /** The last day with an occurrence that [time] still allows. */
    fun lastDay(time: LocalDateTime): LocalDate =
        if (oldTime != null && time.toLocalTime() < oldTime) time.toLocalDate().minusDays(1) else time.toLocalDate()

    fun movedUntil(value: String): String = when (val until = untilOf(value)) {
        null -> value
        is Until.Day -> {
            val day = until.day.plusDays(days)
            if (oldTime == null && newTime != null) day.atTime(newTime).atZone(zone).toInstant().asUntil() else BasicDate.format(day)
        }
        is Until.Local ->
            if (newTime == null) BasicDate.format(lastDay(until.time).plusDays(days)) else BasicTime.format(moved(until.time))
        is Until.Utc -> {
            val local = until.time.atZone(zone).toLocalDateTime()
            if (newTime == null) BasicDate.format(lastDay(local).plusDays(days)) else moved(local).atZone(zone).toInstant().asUntil()
        }
    }
    return parts.filterNot { (name, _) -> simple && days != 0L && name in setOf("BYDAY", "BYMONTHDAY", "BYMONTH") }
        .map { (name, value) -> name to if (name == "UNTIL") movedUntil(value) else value }.asRule()
}

/** The times of EXDATE as Android stores them: comma-separated in UTC, or lines of "zone;times". Days count from midnight UTC. */
fun parseDates(text: String): List<Instant> = text.lines().flatMap { line ->
    val zone = try {
        ZoneId.of(line.substringBefore(';', "UTC").trim())
    } catch (_: DateTimeException) {
        ZoneOffset.UTC
    }
    line.substringAfter(';').split(',').mapNotNull {
        when (val time = untilOf(it.trim())) {
            null -> null
            is Until.Day -> time.day.atStartOfDay(ZoneOffset.UTC).toInstant()
            is Until.Local -> time.time.atZone(zone).toInstant()
            is Until.Utc -> time.time
        }
    }
}

fun List<Instant>.asDates(allDay: Boolean): String =
    joinToString(",") { if (allDay) BasicDate.format(it.atOffset(ZoneOffset.UTC).toLocalDate()) else it.asUntil() }
