package eu.clearcal.app.data

import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Instances
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.days
import eu.clearcal.app.core.spanOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

interface CalendarSource {
    /** Emits once at the start, then on every provider change. */
    val changes: Flow<Unit>
    suspend fun calendars(): List<PhoneCalendar>
    suspend fun occurrences(from: LocalDate, to: LocalDate, zone: ZoneId): List<Occurrence>
}

/** Reads the calendars Android holds. Without calendar access everything is empty. */
class PhoneCalendarSource(context: Context) : CalendarSource {
    private val resolver = context.applicationContext.contentResolver

    @OptIn(FlowPreview::class)
    override val changes: Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        // Refused without calendar access. The app only listens once it has access, and Android ends it when access is taken away.
        try {
            resolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        } catch (_: SecurityException) {
        }
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.conflate().debounce(300).onStart { emit(Unit) }

    override suspend fun calendars(): List<PhoneCalendar> = query(
        Calendars.CONTENT_URI,
        arrayOf(
            Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE,
            Calendars.CALENDAR_COLOR, Calendars.VISIBLE, Calendars.CALENDAR_ACCESS_LEVEL, Calendars.MAX_REMINDERS,
        ),
        order = "${Calendars.ACCOUNT_NAME}, ${Calendars.CALENDAR_DISPLAY_NAME}",
    ) {
        PhoneCalendar(
            id = getLong(0), name = text(1), accountName = text(2), accountType = text(3),
            color = opaque(4), visibleInSystem = getInt(5) != 0,
            writable = getInt(6) >= Calendars.CAL_ACCESS_CONTRIBUTOR, maxReminders = getInt(7).coerceAtLeast(1),
        )
    }

    override suspend fun occurrences(from: LocalDate, to: LocalDate, zone: ZoneId): List<Occurrence> {
        // One day more on both sides, because all-day events are stored in UTC.
        val begin = from.minusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val end = to.plusDays(2).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return query(
            Instances.CONTENT_URI.buildUpon().appendPath("$begin").appendPath("$end").build(),
            arrayOf(
                Instances.EVENT_ID, Instances.CALENDAR_ID, Instances.TITLE, Instances.EVENT_LOCATION,
                Instances.DISPLAY_COLOR, Instances.CALENDAR_COLOR, Instances.BEGIN, Instances.END, Instances.ALL_DAY,
                Instances.ORIGINAL_ID,
            ),
            // The status is null for most events.
            where = "${Instances.STATUS} IS NULL OR ${Instances.STATUS} != ${Instances.STATUS_CANCELED}",
        ) {
            Occurrence(
                eventId = getLong(0), calendarId = getLong(1), title = text(2), location = text(3),
                color = opaque(4), calendarColor = opaque(5), span = spanOf(getLong(6), getLong(7), getInt(8) != 0),
                seriesId = if (isNull(9)) null else getLong(9),
            )
        }.filter { val days = it.span.days(zone); days.start <= to && days.endInclusive >= from }
    }

    private suspend fun <T> query(
        uri: Uri, columns: Array<String>, where: String? = null, order: String? = null, row: Cursor.() -> T,
    ): List<T> = withContext(Dispatchers.IO) {
        try {
            resolver.query(uri, columns, where, null, order)?.use { cursor ->
                buildList { while (cursor.moveToNext()) add(cursor.row()) }
            }.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
    }
}

internal fun Cursor.text(column: Int): String = getString(column).orEmpty()

internal fun Cursor.opaque(column: Int): Int = getInt(column) or 0xFF000000.toInt()
