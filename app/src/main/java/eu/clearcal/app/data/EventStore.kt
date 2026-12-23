package eu.clearcal.app.data

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.provider.CalendarContract.Reminders
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.spanOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId

interface EventStore {
    /** null: gone or no access. */
    suspend fun read(eventId: Long, occurrenceBegin: Instant): EventDetails?
}

/** The only place that writes events to the calendars Android holds. */
class PhoneEventStore(context: Context) : EventStore {
    private val resolver = context.applicationContext.contentResolver

    override suspend fun read(eventId: Long, occurrenceBegin: Instant): EventDetails? = withContext(Dispatchers.IO) {
        try {
            details(eventId, occurrenceBegin)
        } catch (_: SecurityException) {
            null
        }
    }

    private fun details(eventId: Long, begin: Instant): EventDetails? {
        val event = row(eventId) ?: return null
        val end = endOf(eventId, begin.toEpochMilli()) ?: return null
        val series = event.seriesId?.let(::row)
        val guests = guestsOf(eventId)
        val hasGuests = guests.any { !it.equals(event.owner, ignoreCase = true) }
        val isMine = event.organizer.isEmpty() || event.organizer.equals(event.owner, ignoreCase = true)
        return EventDetails(
            eventId = eventId,
            occurrenceBegin = begin,
            draft = EventDraft(
                calendarId = event.calendarId, title = event.title, location = event.location, description = event.description,
                span = spanOf(begin.toEpochMilli(), end, event.allDay), zone = event.zone, rule = event.rule,
                reminders = remindersOf(eventId).map { it.second }.distinct().sorted(), color = event.color,
            ),
            writable = event.access >= Calendars.CAL_ACCESS_CONTRIBUTOR && (!hasGuests || isMine || event.guestsCanModify),
            isSeries = event.repeats || event.seriesId != null,
            seriesId = event.seriesId,
            originalBegin = event.originalBegin?.let(Instant::ofEpochMilli),
            hasGuests = hasGuests,
            hasExtraDates = (series ?: event).hasExtraDates,
        )
    }

    /** What is stored about an event, whichever occurrence is meant. */
    private class Row(
        val calendarId: Long, val title: String, val location: String, val description: String, val allDay: Boolean, val zone: ZoneId,
        val rule: String?, val extraDates: String, val extraRules: String, val color: Int?, val seriesId: Long?, val originalBegin: Long?,
        val organizer: String, val owner: String, val guestsCanModify: Boolean, val access: Int,
    ) {
        val repeats get() = rule != null || extraDates.isNotEmpty()
        val hasExtraDates get() = extraDates.isNotEmpty() || extraRules.isNotEmpty() || rule.orEmpty().trim().contains('\n')
    }

    private fun row(eventId: Long): Row? = query(
        ContentUris.withAppendedId(Events.CONTENT_URI, eventId),
        arrayOf(
            Events.CALENDAR_ID, Events.TITLE, Events.EVENT_LOCATION, Events.DESCRIPTION, Events.ALL_DAY, Events.EVENT_TIMEZONE,
            Events.RRULE, Events.RDATE, Events.EXRULE, Events.EVENT_COLOR, Events.ORIGINAL_ID, Events.ORIGINAL_INSTANCE_TIME,
            Events.ORGANIZER, Events.OWNER_ACCOUNT, Events.GUESTS_CAN_MODIFY, Events.CALENDAR_ACCESS_LEVEL,
        ),
        "${Events.DELETED} = 0 AND (${Events.STATUS} IS NULL OR ${Events.STATUS} != ${Events.STATUS_CANCELED})",
    ) {
        Row(
            calendarId = getLong(0), title = text(1), location = text(2), description = text(3), allDay = getInt(4) != 0,
            zone = zoneOf(text(5)), rule = text(6).ifBlank { null }, extraDates = text(7).trim(), extraRules = text(8).trim(),
            color = if (isNull(9)) null else opaque(9), seriesId = if (isNull(10)) null else getLong(10),
            originalBegin = if (isNull(11)) null else getLong(11), organizer = text(12), owner = text(13),
            guestsCanModify = getInt(14) != 0, access = getInt(15),
        )
    }.firstOrNull()

    /** The end of the occurrence that begins at exactly this time. */
    private fun endOf(eventId: Long, begin: Long): Long? = query(
        Instances.CONTENT_URI.buildUpon().appendPath("$begin").appendPath("$begin").build(), arrayOf(Instances.END),
        "${Instances.EVENT_ID} = $eventId AND ${Instances.BEGIN} = $begin",
    ) { getLong(0) }.firstOrNull()

    /** Row ids and minutes. Reminders by e-mail or text message are never touched and never shown. */
    private fun remindersOf(eventId: Long): List<Pair<Long, Int>> = query(
        Reminders.CONTENT_URI, arrayOf(Reminders._ID, Reminders.MINUTES),
        "${Reminders.EVENT_ID} = $eventId AND ${Reminders.MINUTES} >= 0 AND " +
            "${Reminders.METHOD} IN (${Reminders.METHOD_DEFAULT}, ${Reminders.METHOD_ALERT})",
    ) { getLong(0) to getInt(1) }

    private fun guestsOf(eventId: Long): List<String> =
        query(Attendees.CONTENT_URI, arrayOf(Attendees.ATTENDEE_EMAIL), "${Attendees.EVENT_ID} = $eventId") { text(0) }

    private fun <T> query(uri: Uri, columns: Array<String>, where: String, row: Cursor.() -> T): List<T> =
        resolver.query(uri, columns, where, null, null)?.use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.row()) }
        }.orEmpty()
}

private fun zoneOf(id: String): ZoneId = try {
    ZoneId.of(id)
} catch (_: DateTimeException) {
    ZoneId.systemDefault()
}
