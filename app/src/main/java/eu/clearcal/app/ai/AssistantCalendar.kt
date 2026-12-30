package eu.clearcal.app.ai

import eu.clearcal.app.Now
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.groupByDay
import eu.clearcal.app.data.CalendarSource
import eu.clearcal.app.data.EventStore
import eu.clearcal.app.data.SettingsStore
import eu.clearcal.app.data.defaultCalendar
import eu.clearcal.app.data.shows
import kotlinx.coroutines.flow.first
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** The user has not allowed assistants. */
class AssistantOff : Exception("The user has not allowed AI assistants in clearcal.")

/** An event as an assistant gets it. Times are local, "2026-12-31T19:00", all-day events only dates. */
data class FoundEvent(
    val title: String,
    val start: String,
    /** For all-day events the last day. */
    val end: String,
    val isAllDay: Boolean,
    val location: String,
    val calendar: String,
)

private const val MAX_DAYS = 366L

/** What an assistant may do: read the shown calendars and add to the default one. Nothing is changed or deleted. */
class AssistantCalendar(
    private val source: CalendarSource,
    private val store: SettingsStore,
    private val events: EventStore,
    private val clock: () -> Now,
) {
    private suspend fun allowed() = store.settings.first().also { if (!it.assistantAccess) throw AssistantOff() }

    suspend fun list(from: String, to: String): List<FoundEvent> {
        val settings = allowed()
        val first = date(from)
        val last = date(to)
        require(last >= first) { "The last day is before the first." }
        require(ChronoUnit.DAYS.between(first, last) < MAX_DAYS) { "Ask for at most $MAX_DAYS days at once." }
        val zone = clock().zone
        val shown = source.calendars().filter(settings::shows).associateBy { it.id }
        val found = source.occurrences(first, last, zone).filter { it.calendarId in shown }
        // Events over several days are in every one of them.
        return groupByDay(found, first, last, zone).values.flatten().distinct()
            .map { event(it.title, it.span, it.location, shown.getValue(it.calendarId).name, zone) }
    }

    suspend fun create(title: String, start: String, end: String?, location: String?, description: String?): FoundEvent {
        val settings = allowed()
        require(title.isNotBlank()) { "An event needs a title." }
        val zone = clock().zone
        val span = span(start, end?.takeIf { it.isNotBlank() }, zone)
        val calendar = checkNotNull(settings.defaultCalendar(source.calendars())) { "There is no calendar to add to." }
        val reminder = if (span is Span.AllDay) settings.allDayReminder else settings.timedReminder
        val draft = EventDraft(
            calendar.id, title.trim(), location.orEmpty(), description.orEmpty(), span, zone, rule = null,
            reminders = listOfNotNull(reminder), color = null,
        )
        checkNotNull(events.create(draft)) { "The event could not be saved." }
        return event(draft.title, span, draft.location, calendar.name, zone)
    }

    private fun span(start: String, end: String?, zone: ZoneId): Span {
        if ('T' !in start) {
            val first = date(start)
            val last = end?.let(::date) ?: first
            require(last >= first) { "The end is before the start." }
            return Span.AllDay(first, last)
        }
        val begin = dateTime(start)
        val stop = end?.let(::dateTime) ?: begin.plusHours(1)
        require(stop >= begin) { "The end is before the start." }
        return Span.Timed(begin.atZone(zone).toInstant(), stop.atZone(zone).toInstant())
    }

    private fun event(title: String, span: Span, location: String, calendar: String, zone: ZoneId): FoundEvent {
        val (start, end) = when (span) {
            is Span.AllDay -> "${span.first}" to "${span.last}"
            is Span.Timed -> "${span.begin.atZone(zone).toLocalDateTime()}" to "${span.end.atZone(zone).toLocalDateTime()}"
        }
        return FoundEvent(title, start, end, span is Span.AllDay, location, calendar)
    }

    private fun date(text: String): LocalDate = parse(text, "2026-12-31") { LocalDate.parse(it) }
    private fun dateTime(text: String): LocalDateTime = parse(text, "2026-12-31T19:00") { LocalDateTime.parse(it) }

    private fun <T> parse(text: String, like: String, read: (String) -> T): T = try {
        read(text.trim())
    } catch (e: DateTimeException) {
        throw IllegalArgumentException("\"$text\" is not like $like.", e)
    }
}
