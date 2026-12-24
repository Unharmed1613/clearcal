package eu.clearcal.app

import android.content.Intent
import android.os.BadParcelableException
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.Pages
import eu.clearcal.app.core.Span
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** What another app, the launcher or a notification wants to see. */
sealed interface IntentRequest {
    /** [begin] null: the occurrence is not named. */
    data class ShowEvent(val eventId: Long, val begin: Instant?) : IntentRequest
    data class EditEvent(val eventId: Long, val begin: Instant?) : IntentRequest
    data class ShowDay(val day: LocalDate) : IntentRequest

    /** [prefilled] null: nothing was handed over, as with the plus button. */
    data class NewEvent(val prefilled: EventDraft?) : IntentRequest
}

private const val EVENT_LIST = "vnd.android.cursor.dir/event"
private const val MAX_TEXT = 10_000
private const val DAY_MILLIS = 86_400_000L

/** Any app can send these, so whatever does not make sense is left out. null: only the app itself is meant. */
fun readIntent(intent: Intent, now: Now): IntentRequest? {
    val path = intent.data?.takeIf { it.scheme == "content" && it.authority == CalendarContract.AUTHORITY }?.pathSegments
    val eventId = path?.takeIf { it.size == 2 && it[0] == "events" }?.get(1)?.toLongOrNull()
    val begin = intent.time(CalendarContract.EXTRA_EVENT_BEGIN_TIME)
    val isList = intent.type == EVENT_LIST || intent.data == Events.CONTENT_URI
    return when (intent.action) {
        Intent.ACTION_VIEW -> when {
            eventId != null -> IntentRequest.ShowEvent(eventId, begin)
            path?.firstOrNull() == "time" -> IntentRequest.ShowDay(
                path.getOrNull(1)?.toLongOrNull()?.let(::plausible)?.atZone(now.zone)?.toLocalDate() ?: now.today,
            )
            else -> null
        }
        Intent.ACTION_EDIT -> when {
            eventId != null -> IntentRequest.EditEvent(eventId, begin)
            isList -> IntentRequest.NewEvent(readDraft(intent, now))
            else -> null
        }
        Intent.ACTION_INSERT -> if (isList) IntentRequest.NewEvent(readDraft(intent, now)) else null
        else -> null
    }
}

private fun readDraft(intent: Intent, now: Now): EventDraft? {
    val title = intent.text(Events.TITLE)
    val location = intent.text(Events.EVENT_LOCATION)
    val description = intent.text(Events.DESCRIPTION)
    val rule = intent.text(Events.RRULE).trim().takeIf(::isRule)
    val allDay = intent.read(false) { getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false) }
    val begin = intent.time(CalendarContract.EXTRA_EVENT_BEGIN_TIME)
    if (begin == null && !allDay && rule == null && listOf(title, location, description).all(String::isBlank)) return null
    val start = begin ?: now.time.atZone(now.zone).truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()
    val end = intent.time(CalendarContract.EXTRA_EVENT_END_TIME)?.takeIf { begin != null && it > start }
    return EventDraft(
        // The form sets calendar and reminders.
        calendarId = 0, title = title, location = location, description = description,
        span = if (allDay) allDaySpan(start, end, now.zone) else Span.Timed(start, end ?: start.plus(Duration.ofHours(1))),
        zone = now.zone, rule = rule, reminders = emptyList(), color = null,
    )
}

/** Midnight in UTC, as Android stores it, or midnight on the phone. The end is not part of the event. */
private fun allDaySpan(begin: Instant, end: Instant?, phoneZone: ZoneId): Span.AllDay {
    val zone = if (begin.toEpochMilli() % DAY_MILLIS == 0L) ZoneOffset.UTC else phoneZone
    val first = begin.atZone(zone).toLocalDate()
    return Span.AllDay(first, end?.minusMillis(1)?.atZone(zone)?.toLocalDate() ?: first)
}

/** An endless text could not be kept while the app is in the background. */
private fun Intent.text(name: String): String = read("") { getCharSequenceExtra(name)?.toString().orEmpty().take(MAX_TEXT) }

private fun Intent.time(name: String): Instant? = read(null) { plausible(getLongExtra(name, Long.MIN_VALUE)) }

/** Android fails on all extras if one is of a class that only the sender knows. */
private fun <T> Intent.read(otherwise: T, read: Intent.() -> T): T = try {
    read()
} catch (_: BadParcelableException) {
    otherwise
}

private fun plausible(millis: Long): Instant? = Instant.ofEpochMilli(millis).takeIf { it.atZone(ZoneOffset.UTC).toLocalDate() in Pages }

private val RULE_PART = Regex("(UNTIL=\\d{8}(T\\d{6}Z?)?|(COUNT|INTERVAL)=\\d{1,5}|WKST=[A-Z]{2}|BY[A-Z]+=[-+A-Z0-9,]+)")

private fun isRule(text: String): Boolean {
    val parts = text.split(';')
    return parts[0] in listOf("FREQ=DAILY", "FREQ=WEEKLY", "FREQ=MONTHLY", "FREQ=YEARLY") && parts.drop(1).all(RULE_PART::matches)
}
