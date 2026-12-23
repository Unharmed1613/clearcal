package eu.clearcal.app.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Colors
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.provider.CalendarContract.Reminders
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")

/** A local calendar of its own for each test. Only this one is ever deleted, by its id. */
class TestCalendar(
    private val resolver: ContentResolver, access: Int = Calendars.CAL_ACCESS_OWNER,
    private val accountType: String = CalendarContract.ACCOUNT_TYPE_LOCAL,
) {
    private val account = "clearcal-test-${UUID.randomUUID()}"
    val id: Long = ContentUris.parseId(
        resolver.insert(
            Calendars.CONTENT_URI.asSyncAdapter(),
            valuesOf(
                Calendars.ACCOUNT_NAME to account, Calendars.ACCOUNT_TYPE to accountType,
                Calendars.NAME to account, Calendars.CALENDAR_DISPLAY_NAME to account, Calendars.CALENDAR_COLOR to 0xFF2D628C.toInt(),
                Calendars.CALENDAR_ACCESS_LEVEL to access, Calendars.OWNER_ACCOUNT to OWNER,
                Calendars.VISIBLE to 1, Calendars.SYNC_EVENTS to 1,
            ),
        )!!,
    )

    fun remove() {
        // Only those of the account of this calendar.
        resolver.delete(Colors.CONTENT_URI.asSyncAdapter(), "${Colors.ACCOUNT_NAME} = ?", arrayOf(account))
        resolver.delete(ContentUris.withAppendedId(Calendars.CONTENT_URI, id).asSyncAdapter(), null, null)
    }

    /** An event from 15:00 to 16:00 in Berlin on Tuesday, 1 December 2026, unless [values] say otherwise. */
    fun event(vararg values: Pair<String, Any?>): Long {
        val all = valuesOf(
            Events.CALENDAR_ID to id, Events.TITLE to "Dentist", Events.DTSTART to at("2026-12-01T15:00"),
            Events.EVENT_TIMEZONE to BERLIN.id, *values,
        )
        val repeats = all.getAsString(Events.RRULE) != null || all.getAsString(Events.RDATE) != null
        if (repeats && !all.containsKey(Events.DURATION)) all.put(Events.DURATION, "PT1H")
        if (!repeats && !all.containsKey(Events.DTEND)) all.put(Events.DTEND, all.getAsLong(Events.DTSTART) + 3_600_000)
        // As the sync adapter, because organizer and access level are not open to apps.
        return ContentUris.parseId(resolver.insert(Events.CONTENT_URI.asSyncAdapter(), all)!!)
    }

    fun reminder(event: Long, minutes: Int, method: Int = Reminders.METHOD_ALERT): Long = ContentUris.parseId(
        resolver.insert(
            Reminders.CONTENT_URI.asSyncAdapter(),
            valuesOf(Reminders.EVENT_ID to event, Reminders.MINUTES to minutes, Reminders.METHOD to method),
        )!!,
    )

    fun guest(event: Long, email: String) {
        resolver.insert(
            Attendees.CONTENT_URI.asSyncAdapter(),
            valuesOf(
                Attendees.EVENT_ID to event, Attendees.ATTENDEE_EMAIL to email, Attendees.ATTENDEE_NAME to email,
                Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED, Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE,
                Attendees.ATTENDEE_STATUS to Attendees.ATTENDEE_STATUS_INVITED,
            ),
        )
    }

    /** A color that the server of the account offers for events. */
    fun color(key: String, color: Int) {
        resolver.insert(
            Colors.CONTENT_URI.asSyncAdapter(),
            valuesOf(Colors.COLOR_TYPE to Colors.TYPE_EVENT, Colors.COLOR_KEY to key, Colors.COLOR to color),
        )
    }

    /** Moves or cancels one occurrence like another app would. Returns the id of the exception. */
    fun exception(series: Long, original: Long, vararg values: Pair<String, Any?>): Long = ContentUris.parseId(
        resolver.insert(
            ContentUris.withAppendedId(Events.CONTENT_EXCEPTION_URI, series).asSyncAdapter(),
            valuesOf(Events.ORIGINAL_INSTANCE_TIME to original, *values),
        )!!,
    )

    /** Everything stored about an event, apart from bookkeeping. */
    fun rowOf(event: Long): Map<String, String?> =
        rows(Events.CONTENT_URI, "${Events._ID} = $event").single() - setOf(Events.DIRTY, Events.MUTATORS, Events.LAST_DATE, Events._SYNC_ID)

    fun hasRow(event: Long) = rows(Events.CONTENT_URI, "${Events._ID} = $event AND ${Events.DELETED} = 0").isNotEmpty()

    fun eventIds(): List<Long> =
        rows(Events.CONTENT_URI, "${Events.CALENDAR_ID} = $id AND ${Events.DELETED} = 0").map { it.getValue(Events._ID)!!.toLong() }.sorted()

    /** Method and minutes by row id. */
    fun reminders(event: Long): Map<Long, Pair<Int, Int>> = rows(Reminders.CONTENT_URI, "${Reminders.EVENT_ID} = $event").associate {
        it.getValue(Reminders._ID)!!.toLong() to (it.getValue(Reminders.METHOD)!!.toInt() to it.getValue(Reminders.MINUTES)!!.toInt())
    }

    fun guests(event: Long): List<String?> =
        rows(Attendees.CONTENT_URI, "${Attendees.EVENT_ID} = $event").map { it[Attendees.ATTENDEE_EMAIL] }.sortedBy { it }

    /** "2026-12-01T15:00 2026-12-01T16:00 Dentist" for every shown occurrence of this calendar, in Berlin time. */
    fun instances(from: String = "2026-01-01T00:00", to: String = "2028-01-01T00:00"): List<String> {
        val uri = Instances.CONTENT_URI.buildUpon().appendPath("${at(from)}").appendPath("${at(to)}").build()
        return rows(uri, "${Instances.CALENDAR_ID} = $id").filter { it[Instances.STATUS] != "${Instances.STATUS_CANCELED}" }.map {
            fun time(column: String) = LocalDateTime.ofEpochSecond(it.getValue(column)!!.toLong() / 1000, 0, ZoneOffset.UTC)
                .atZone(ZoneOffset.UTC).withZoneSameInstant(if (it[Instances.ALL_DAY] == "1") ZoneOffset.UTC else BERLIN).toLocalDateTime()
            "${time(Instances.BEGIN)} ${time(Instances.END)} ${it[Instances.TITLE]}"
        }.sorted()
    }

    private fun rows(uri: Uri, where: String): List<Map<String, String?>> = resolver.query(uri, null, where, null, null)!!.use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.columnNames.withIndex().associate { (i, name) -> name to cursor.getString(i) }) }
    }

    private fun Uri.asSyncAdapter() = buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, account)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, accountType).build()

    companion object {
        const val OWNER = "clearcal-test@example.org"
    }
}

/** Berlin local time in milliseconds. */
fun at(text: String): Long = LocalDateTime.parse(text).atZone(BERLIN).toInstant().toEpochMilli()

/** Midnight UTC of a day in milliseconds. */
fun utc(day: String): Long = java.time.LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun valuesOf(vararg pairs: Pair<String, Any?>) = ContentValues().apply {
    for ((key, value) in pairs) when (value) {
        null -> putNull(key)
        is String -> put(key, value)
        is Int -> put(key, value)
        is Long -> put(key, value)
        else -> error("$key: $value")
    }
}

/** Granting needs UiAutomation, which only one app on the device can use at a time. So it is left alone when access is there. */
fun calendarAccess(): TestRule {
    val needed = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    return if (needed.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) RuleChain.emptyRuleChain()
    else GrantPermissionRule.grant(*needed)
}
