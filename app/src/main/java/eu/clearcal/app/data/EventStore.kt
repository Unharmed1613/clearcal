package eu.clearcal.app.data

import android.content.ContentProviderOperation
import android.content.ContentProviderResult
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.OperationApplicationException
import android.database.Cursor
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.RemoteException
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Colors
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.provider.CalendarContract.Reminders
import eu.clearcal.app.core.DraftField
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.PALETTE
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.asDates
import eu.clearcal.app.core.beginInstant
import eu.clearcal.app.core.changedFields
import eu.clearcal.app.core.clashingFields
import eu.clearcal.app.core.merge
import eu.clearcal.app.core.moveSeries
import eu.clearcal.app.core.movedRule
import eu.clearcal.app.core.parseDates
import eu.clearcal.app.core.spanOf
import eu.clearcal.app.core.splitRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class SaveResult {
    SAVED, CHANGED_ELSEWHERE, GONE,

    /** The series is still there, but it has no unchanged occurrence at this time any more. */
    OCCURRENCE_GONE, NOT_WRITABLE, FAILED,
}

interface EventStore {
    /** null: gone or no access. */
    suspend fun read(eventId: Long, occurrenceBegin: Instant): EventDetails?

    /** The occurrence that begins at [begin], else the first from [begin] or [now] on, else the last one. */
    suspend fun find(eventId: Long, begin: Instant?, now: Instant): EventDetails?

    /** Reads the same event again, also when it was moved elsewhere in the meantime. */
    suspend fun current(original: EventDetails): EventDetails?

    /** The id of the new event. null: not stored. */
    suspend fun create(draft: EventDraft): Long?
    suspend fun update(original: EventDetails, changed: EventDraft, scope: SeriesScope): SaveResult
    suspend fun delete(original: EventDetails, scope: SeriesScope): SaveResult

    /** Changed or deleted occurrences that this scope would reset. [changed] null: a deletion, which resets none. */
    suspend fun resetCount(original: EventDetails, changed: EventDraft?, scope: SeriesScope): Int

    /** The colors an event of this calendar can have. Empty: the account knows none. */
    suspend fun eventColors(calendarId: Long): List<Int>
}

private val SEARCH_DAYS = listOf(31L, 366L, 1830L)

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

    override suspend fun find(eventId: Long, begin: Instant?, now: Instant): EventDetails? = withContext(Dispatchers.IO) {
        try {
            begin?.let { details(eventId, it) } ?: nearest(eventId, (begin ?: now).toEpochMilli())?.let { details(eventId, Instant.ofEpochMilli(it)) }
        } catch (_: SecurityException) {
            null
        }
    }

    private fun nearest(eventId: Long, time: Long): Long? {
        val event = row(eventId) ?: return null
        if (!event.repeats) return event.start
        // Android works out all events of the asked time, so the far years come only if needed.
        for (days in SEARCH_DAYS) begins(eventId, time, time + Duration.ofDays(days).toMillis()).minOrNull()?.let { return it }
        for (days in SEARCH_DAYS) begins(eventId, time - Duration.ofDays(days).toMillis(), time).maxOrNull()?.let { return it }
        return event.start
    }

    private fun begins(eventId: Long, from: Long, to: Long): List<Long> = query(
        Instances.CONTENT_URI.buildUpon().appendPath("$from").appendPath("$to").build(), arrayOf(Instances.BEGIN),
        "${Instances.EVENT_ID} = $eventId",
    ) { getLong(0) }

    override suspend fun current(original: EventDetails): EventDetails? = withContext(Dispatchers.IO) {
        try {
            again(original)
        } catch (_: SecurityException) {
            null
        }
    }

    /** A single event may have been moved, so it is not looked for at its old begin only. */
    private fun again(original: EventDetails): EventDetails? {
        details(original.eventId, original.occurrenceBegin)?.let { return it }
        val event = row(original.eventId)?.takeIf { !it.repeats } ?: return null
        return details(original.eventId, Instant.ofEpochMilli(event.start))
    }

    private fun missing(original: EventDetails) = if (row(original.eventId) == null) SaveResult.GONE else SaveResult.OCCURRENCE_GONE

    override suspend fun create(draft: EventDraft): Long? = write(null) {
        if (!isWritable(draft.calendarId)) return@write null
        val batch = Batch()
        batch.insertEvent(draft, draft.span, draft.rule)
        batch.run().first().uri?.let(ContentUris::parseId)
    }

    override suspend fun update(original: EventDetails, changed: EventDraft, scope: SeriesScope): SaveResult = write(SaveResult.FAILED) {
        val stored = again(original) ?: return@write missing(original)
        val event = row(stored.eventId) ?: return@write SaveResult.GONE
        if (!stored.writable) return@write SaveResult.NOT_WRITABLE
        if (clashingFields(original.draft, stored.draft, changed).isNotEmpty()) return@write SaveResult.CHANGED_ELSEWHERE
        val target = merge(original.draft, stored.draft, changed)
        val fields = changedFields(stored.draft, target)
        if (fields.isEmpty()) return@write SaveResult.SAVED
        // Guests may have come while the form was open.
        if (DraftField.CALENDAR in fields && !stored.canChangeCalendar) return@write SaveResult.NOT_WRITABLE
        if (DraftField.RULE in fields && stored.seriesId != null) return@write SaveResult.NOT_WRITABLE

        val batch = Batch()
        when {
            DraftField.CALENDAR in fields -> {
                if (!isWritable(target.calendarId)) return@write SaveResult.NOT_WRITABLE
                return@write replace(stored, event, target, fields)
            }
            stored.seriesId != null -> batch.changeOne(stored.seriesId) {
                batch.updateEvent(stored.eventId, target, fields, target.span, rule = null, repeats = false)
            }
            !event.repeats -> batch.updateEvent(stored.eventId, target, fields, target.span, target.rule, repeats = target.rule != null)
            scope == SeriesScope.THIS && event.awaitsSync -> batch.detachOccurrence(stored, event, target)
            scope == SeriesScope.THIS -> batch.changeOne(stored.eventId) { batch.insertException(stored, target, fields) }
            scope == SeriesScope.THIS_AND_FOLLOWING && passed(stored.eventId, event, stored.occurrenceBegin) > 0 ->
                batch.split(stored, event, target, fields)
            fields.movesSeries() && event.synced && !event.isLocal && exceptionsOf(stored.eventId).isNotEmpty() -> {
                // Servers keep the date of a deleted exception canceled, Google also after the series was changed. Only a new series has all dates.
                if (stored.canChangeCalendar) return@write replace(stored, event, target, fields)
                // A new series would lose the guests and extra dates. At another time the canceled dates do not matter.
                if (hasSameTime(stored, target)) return@write SaveResult.NOT_WRITABLE
                batch.updateSeries(stored, event, target, fields)
            }
            else -> batch.updateSeries(stored, event, target, fields)
        }
        batch.run()
        SaveResult.SAVED
    }

    override suspend fun delete(original: EventDetails, scope: SeriesScope): SaveResult = write(SaveResult.FAILED) {
        val stored = again(original) ?: return@write missing(original)
        if (!stored.writable) return@write SaveResult.NOT_WRITABLE
        if (changedFields(original.draft, stored.draft).isNotEmpty()) return@write SaveResult.CHANGED_ELSEWHERE
        val seriesId = stored.seriesId ?: stored.eventId
        val cut = stored.originalBegin ?: stored.occurrenceBegin
        val batch = Batch()
        when {
            !stored.isSeries -> batch.deleteEvent(stored.eventId)
            scope == SeriesScope.THIS -> batch.cancelOccurrence(stored)
            else -> {
                val series = row(seriesId) ?: return@write SaveResult.GONE
                val passed = if (scope == SeriesScope.ALL) 0 else passed(seriesId, series, cut)
                if (passed > 0 && series.rule != null) {
                    batch.endBefore(seriesId, series, cut, passed)
                } else {
                    for (exception in exceptionsOf(seriesId)) batch.deleteEvent(exception.id)
                    batch.deleteEvent(seriesId)
                }
            }
        }
        batch.run()
        SaveResult.SAVED
    }

    override suspend fun resetCount(original: EventDetails, changed: EventDraft?, scope: SeriesScope): Int = write(0) {
        val event = row(original.eventId)
        if (changed == null || scope == SeriesScope.THIS || event == null || !event.repeats) return@write 0
        val fields = changedFields(original.draft, changed)
        val follows = scope == SeriesScope.THIS_AND_FOLLOWING && passed(original.eventId, event, original.occurrenceBegin) > 0
        if (!follows && DraftField.CALENDAR !in fields && !fields.movesSeries()) return@write 0
        val from = if (follows) original.occurrenceBegin.toEpochMilli() else Long.MIN_VALUE
        val exceptions = exceptionsOf(original.eventId).filter { it.originalBegin >= from }
        if (fields.movesSeries()) exceptions.size + event.deletedDates.count { it.toEpochMilli() >= from }
        else exceptions.count { !it.canceled }
    }

    override suspend fun eventColors(calendarId: Long): List<Int> = withContext(Dispatchers.IO) {
        try {
            accountColors(calendarId).values.distinct().ifEmpty { if (isLocal(calendarId)) PALETTE else emptyList() }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    /** By key, in the order of the account. */
    private fun accountColors(calendarId: Long): Map<String, Int> {
        val (name, type) = accountOf(calendarId) ?: return emptyMap()
        return resolver.query(
            Colors.CONTENT_URI, arrayOf(Colors.COLOR_KEY, Colors.COLOR),
            "${Colors.ACCOUNT_NAME} = ? AND ${Colors.ACCOUNT_TYPE} = ? AND ${Colors.COLOR_TYPE} = ${Colors.TYPE_EVENT}", arrayOf(name, type), null,
        )?.use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.text(0) to cursor.opaque(1)) } }.orEmpty()
            .sortedWith(compareBy({ it.first.toIntOrNull() ?: Int.MAX_VALUE }, { it.first })).toMap()
    }

    private fun accountOf(calendarId: Long): Pair<String, String>? = query(
        Calendars.CONTENT_URI, arrayOf(Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE), "${Calendars._ID} = $calendarId",
    ) { text(0) to text(1) }.firstOrNull()

    private fun isLocal(calendarId: Long) = accountOf(calendarId)?.second == CalendarContract.ACCOUNT_TYPE_LOCAL

    private suspend fun <T> write(failed: T, block: () -> T): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (_: SecurityException) {
            failed
        } catch (_: RemoteException) {
            failed
        } catch (_: OperationApplicationException) {
            failed
        } catch (_: IllegalArgumentException) {
            failed
        } catch (_: SQLiteException) {
            failed
        }
    }

    private fun hasSameTime(stored: EventDetails, target: EventDraft): Boolean {
        val old = stored.draft.span
        val new = target.span
        if (old !is Span.Timed || new !is Span.Timed) return old is Span.AllDay && new is Span.AllDay
        val zone = stored.draft.zone
        return old.begin.atZone(zone).toLocalTime() == new.begin.atZone(zone).toLocalTime()
    }

    /** The new event, maybe in another calendar, comes first. Only then the old one is deleted, so that a failure never loses it. */
    private fun replace(stored: EventDetails, event: Row, target: EventDraft, fields: Set<DraftField>): SaveResult {
        val copy = Batch()
        if (event.repeats && target.rule != null) {
            val deleted = if (fields.movesSeries()) emptyList() else event.deletedDates + canceledDates(stored.eventId, Long.MIN_VALUE)
            copy.insertEvent(target, firstSpan(stored, event, target), movedRuleOf(stored, target, fields), event, deleted, stored.eventId)
        } else {
            copy.insertEvent(target, target.span, target.rule, event, copyFrom = stored.eventId)
        }
        val created = copy.run().first().uri ?: return SaveResult.FAILED
        try {
            Batch().apply {
                for (exception in exceptionsOf(stored.eventId)) deleteEvent(exception.id)
                deleteEvent(stored.eventId)
            }.run()
        } catch (e: Exception) {
            // Otherwise the event would be there twice.
            resolver.delete(created, null, null)
            throw e
        }
        return SaveResult.SAVED
    }

    private fun Set<DraftField>.movesSeries() = DraftField.TIME in this || DraftField.RULE in this

    private fun firstSpan(stored: EventDetails, event: Row, target: EventDraft): Span {
        val draft = stored.draft
        val length = when (val span = draft.span) {
            is Span.AllDay -> Duration.ofDays(ChronoUnit.DAYS.between(span.first, span.last) + 1)
            is Span.Timed -> Duration.between(span.begin, span.end)
        }
        val first = spanOf(event.start, event.start + length.toMillis(), event.allDay)
        return if (draft.span == target.span) first else moveSeries(first, draft.span, target.span, zoneFor(draft, target), draft.rule)
    }

    /** The rule after the change; an untouched one follows the new time. */
    private fun movedRuleOf(stored: EventDetails, target: EventDraft, fields: Set<DraftField>, rule: String? = stored.draft.rule): String? =
        when {
            DraftField.RULE in fields -> target.rule
            DraftField.TIME in fields && rule != null -> movedRule(rule, stored.draft.span, target.span, zoneFor(stored.draft, target))
            else -> rule
        }

    /** All-day events carry UTC, so the local time comes from the other side of a switch. */
    private fun zoneFor(old: EventDraft, new: EventDraft): ZoneId = if (old.span is Span.AllDay) new.zone else old.zone

    /** Occurrences of the rule before [cut], also deleted and changed ones. */
    private fun passed(seriesId: Long, series: Row, cut: Instant): Int {
        val end = cut.toEpochMilli()
        if (end <= series.start) return 0
        val shown = query(
            Instances.CONTENT_URI.buildUpon().appendPath("${series.start}").appendPath("$end").build(), arrayOf(Instances.BEGIN),
            "${Instances.EVENT_ID} = $seriesId AND ${Instances.BEGIN} < $end",
        ) { getLong(0) }
        val others = exceptionsOf(seriesId).map { it.originalBegin } + series.deletedDates.map { it.toEpochMilli() }
        return (shown + others.filter { it < end }).distinct().size
    }

    private class ChangedOccurrence(val id: Long, val originalBegin: Long, val canceled: Boolean)

    private fun exceptionsOf(seriesId: Long): List<ChangedOccurrence> = query(
        Events.CONTENT_URI, arrayOf(Events._ID, Events.ORIGINAL_INSTANCE_TIME, Events.STATUS),
        "${Events.ORIGINAL_ID} = $seriesId AND ${Events.DELETED} = 0",
    ) { ChangedOccurrence(getLong(0), getLong(1), !isNull(2) && getInt(2) == Events.STATUS_CANCELED) }

    private fun canceledDates(seriesId: Long, from: Long): List<Instant> =
        exceptionsOf(seriesId).filter { it.canceled && it.originalBegin >= from }.map { Instant.ofEpochMilli(it.originalBegin) }

    private fun isWritable(calendarId: Long): Boolean = query(
        Calendars.CONTENT_URI, arrayOf(Calendars.CALENDAR_ACCESS_LEVEL), "${Calendars._ID} = $calendarId",
    ) { getInt(0) >= Calendars.CAL_ACCESS_CONTRIBUTOR }.firstOrNull() == true

    /** Steps that are written together or not at all. */
    private inner class Batch {
        private val steps = ArrayList<ContentProviderOperation>()

        fun run(): Array<ContentProviderResult> = resolver.applyBatch(CalendarContract.AUTHORITY, steps)

        /** [like] and [copyFrom]: the event this one replaces, for what clearcal does not show. */
        fun insertEvent(
            draft: EventDraft, span: Span, rule: String?, like: Row? = null, deleted: List<Instant> = emptyList(), copyFrom: Long? = null,
        ) {
            val index = steps.size
            val step = ContentProviderOperation.newInsert(Events.CONTENT_URI)
                .withValue(Events.CALENDAR_ID, draft.calendarId)
                .withValues(textValues(draft, DraftField.entries.toSet()))
                .withValues(timeValues(span, draft.zone, repeats = rule != null))
                .withValue(Events.RRULE, rule)
            if (like != null) step.withValue(Events.AVAILABILITY, like.availability).withValue(Events.ACCESS_LEVEL, like.accessLevel)
            if (deleted.isNotEmpty()) step.withValue(Events.EXDATE, deleted.distinct().sorted().asDates(span is Span.AllDay))
            steps += step.build()
            val others = copyFrom?.let(::otherRemindersOf).orEmpty()
            for ((minutes, method) in draft.reminders.map { it to Reminders.METHOD_ALERT } + others) {
                steps += ContentProviderOperation.newInsert(Reminders.CONTENT_URI).withValueBackReference(Reminders.EVENT_ID, index)
                    .withValue(Reminders.MINUTES, minutes).withValue(Reminders.METHOD, method).build()
            }
        }

        fun updateEvent(
            eventId: Long, target: EventDraft, fields: Set<DraftField>, span: Span, rule: String?, repeats: Boolean, clearDeleted: Boolean = false,
        ) {
            val values = textValues(target, fields)
            if (fields.movesSeries()) {
                values.putAll(timeValues(span, target.zone, repeats))
                values.put(Events.RRULE, rule)
            }
            if (clearDeleted) values.putNull(Events.EXDATE)
            if (values.size() > 0) {
                steps += ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Events.CONTENT_URI, eventId))
                    .withValues(values).withExpectedCount(1).build()
            }
            if (DraftField.REMINDERS in fields) {
                val stored = remindersOf(eventId)
                for ((id, minutes) in stored) if (minutes !in target.reminders) {
                    steps += ContentProviderOperation.newDelete(ContentUris.withAppendedId(Reminders.CONTENT_URI, id)).build()
                }
                for (minutes in target.reminders - stored.map { it.second }.toSet()) {
                    steps += ContentProviderOperation.newInsert(Reminders.CONTENT_URI).withValue(Reminders.EVENT_ID, eventId)
                        .withValue(Reminders.MINUTES, minutes).withValue(Reminders.METHOD, Reminders.METHOD_ALERT).build()
                }
            }
        }

        fun updateSeries(stored: EventDetails, event: Row, target: EventDraft, fields: Set<DraftField>) {
            val resets = fields.movesSeries()
            val rule = movedRuleOf(stored, target, fields)
            val ends = DraftField.RULE in fields && rule == null && event.extraDates.isEmpty()
            if (resets) for (exception in exceptionsOf(stored.eventId)) deleteEvent(exception.id)
            updateEvent(
                stored.eventId, target, fields, if (ends) target.span else firstSpan(stored, event, target), rule, repeats = !ends,
                clearDeleted = resets,
            )
        }

        /** Android copies everything else, also reminders and guests, from the series. */
        fun insertException(stored: EventDetails, target: EventDraft, fields: Set<DraftField>) {
            val index = steps.size
            val values = textValues(target, fields)
            if (DraftField.TIME in fields) {
                values.putAll(timeValues(target.span, target.zone, repeats = true))
                values.remove(Events.DTEND)
            }
            steps += ContentProviderOperation.newInsert(ContentUris.withAppendedId(Events.CONTENT_EXCEPTION_URI, stored.eventId))
                .withValues(values).withValue(Events.ORIGINAL_INSTANCE_TIME, stored.occurrenceBegin.toEpochMilli()).build()
            if (DraftField.REMINDERS !in fields) return
            steps += ContentProviderOperation.newDelete(Reminders.CONTENT_URI)
                .withSelection("${Reminders.EVENT_ID} = ? AND ${Reminders.METHOD} IN (${Reminders.METHOD_DEFAULT}, ${Reminders.METHOD_ALERT})", arrayOf(""))
                .withSelectionBackReference(0, index).build()
            for (minutes in target.reminders) {
                steps += ContentProviderOperation.newInsert(Reminders.CONTENT_URI).withValueBackReference(Reminders.EVENT_ID, index)
                    .withValue(Reminders.MINUTES, minutes).withValue(Reminders.METHOD, Reminders.METHOD_ALERT).build()
            }
        }

        /** An occurrence that was changed before keeps its row as canceled, else the one of the rule would come back. */
        fun cancelOccurrence(stored: EventDetails) {
            val seriesId = stored.seriesId ?: stored.eventId
            val series = row(seriesId)
            if (series != null && series.awaitsSync) {
                if (stored.seriesId != null) deleteEvent(stored.eventId)
                return leaveOut(seriesId, series, stored.originalBegin ?: stored.occurrenceBegin)
            }
            changeOne(seriesId) {
                steps += if (stored.seriesId != null) {
                    ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Events.CONTENT_URI, stored.eventId))
                        .withValue(Events.STATUS, Events.STATUS_CANCELED).withExpectedCount(1).build()
                } else {
                    ContentProviderOperation.newInsert(ContentUris.withAppendedId(Events.CONTENT_EXCEPTION_URI, stored.eventId))
                        .withValue(Events.ORIGINAL_INSTANCE_TIME, stored.occurrenceBegin.toEpochMilli())
                        .withValue(Events.STATUS, Events.STATUS_CANCELED).build()
                }
            }
        }

        /**
         * Android finds the series of a changed occurrence by the sync id. Without one it forgets all other occurrences.
         * A calendar that exists only on the phone never gets one from a server, so clearcal gives one to the series.
         */
        fun changeOne(seriesId: Long, change: () -> Unit) {
            val series = row(seriesId)
            if (series != null && !series.synced && series.isLocal) {
                val asSyncAdapter = ContentUris.withAppendedId(Events.CONTENT_URI, seriesId).buildUpon()
                    .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                    .appendQueryParameter(Events.ACCOUNT_NAME, series.accountName)
                    .appendQueryParameter(Events.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build()
                steps += ContentProviderOperation.newUpdate(asSyncAdapter).withValue(Events._SYNC_ID, "clearcal-${UUID.randomUUID()}")
                    .withExpectedCount(1).build()
            }
            change()
        }

        /** Before the first sync the sync id is still missing and only the server can give it: the occurrence becomes an event of its own. */
        fun detachOccurrence(stored: EventDetails, series: Row, target: EventDraft) {
            // Guests would not get to know the new event.
            require(!stored.hasGuests) { "not synced yet" }
            insertEvent(target, target.span, rule = null, series, copyFrom = stored.eventId)
            leaveOut(stored.eventId, series, stored.occurrenceBegin)
        }

        private fun leaveOut(seriesId: Long, series: Row, occurrence: Instant) {
            val deleted = (series.deletedDates + occurrence).distinct().sorted()
            steps += ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Events.CONTENT_URI, seriesId))
                .withValues(storedTimes(seriesId)).withValue(Events.EXDATE, deleted.asDates(series.allDay)).withExpectedCount(1).build()
        }

        /** The past stays with the old series, a new one goes on from the edited occurrence. */
        fun split(stored: EventDetails, event: Row, target: EventDraft, fields: Set<DraftField>) {
            val cut = stored.occurrenceBegin
            val rule = event.rule ?: throw IllegalArgumentException("no rule to split")
            val passed = passed(stored.eventId, event, cut)
            val after = splitRule(rule, cut, event.allDay, passed).after
            val deleted = if (fields.movesSeries()) emptyList()
            else event.deletedDates.filter { it >= cut } + canceledDates(stored.eventId, cut.toEpochMilli())
            endBefore(stored.eventId, event, cut, passed)
            insertEvent(target, target.span, movedRuleOf(stored, target, fields, after), event, deleted, stored.eventId)
        }

        fun endBefore(seriesId: Long, series: Row, cut: Instant, passed: Int) {
            for (exception in exceptionsOf(seriesId)) if (exception.originalBegin >= cut.toEpochMilli()) deleteEvent(exception.id)
            steps += ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Events.CONTENT_URI, seriesId))
                .withValues(storedTimes(seriesId)).withValue(Events.RRULE, splitRule(series.rule.orEmpty(), cut, series.allDay, passed).before).withExpectedCount(1).build()
        }

        fun deleteEvent(eventId: Long) {
            steps += ContentProviderOperation.newDelete(ContentUris.withAppendedId(Events.CONTENT_URI, eventId)).build()
        }
    }

    private fun textValues(draft: EventDraft, fields: Set<DraftField>) = ContentValues().apply {
        if (DraftField.TITLE in fields) put(Events.TITLE, draft.title)
        if (DraftField.LOCATION in fields) put(Events.EVENT_LOCATION, draft.location)
        if (DraftField.DESCRIPTION in fields) put(Events.DESCRIPTION, draft.description)
        if (DraftField.COLOR in fields) {
            // Servers know their colors by key. With it Android sets the color itself.
            val key = draft.color?.let { color -> accountColors(draft.calendarId).entries.find { it.value == color }?.key }
            if (key != null) {
                put(Events.EVENT_COLOR_KEY, key)
            } else {
                putNull(Events.EVENT_COLOR_KEY)
                put(Events.EVENT_COLOR, draft.color)
            }
        }
    }

    /** Android wants DTEND for a single event and DURATION for one that repeats, never both. */
    private fun timeValues(span: Span, zone: ZoneId, repeats: Boolean) = ContentValues().apply {
        val begin = span.beginInstant
        val end = when (span) {
            is Span.AllDay -> Span.AllDay(span.last.plusDays(1), span.last.plusDays(1)).beginInstant
            is Span.Timed -> span.end
        }
        val length = Duration.between(begin, end)
        put(Events.ALL_DAY, if (span is Span.AllDay) 1 else 0)
        put(Events.EVENT_TIMEZONE, if (span is Span.AllDay || zone.normalized() == ZoneOffset.UTC) "UTC" else zone.id)
        put(Events.DTSTART, begin.toEpochMilli())
        if (repeats) {
            put(Events.DURATION, if (span is Span.AllDay) "P${length.toDays()}D" else "PT${length.seconds}S")
            putNull(Events.DTEND)
        } else {
            put(Events.DTEND, end.toEpochMilli())
            putNull(Events.DURATION)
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
        val organizer: String, val owner: String, val guestsCanModify: Boolean, val access: Int, val start: Long,
        val deletedDates: List<Instant>, val availability: Int, val accessLevel: Int, val synced: Boolean,
        val accountName: String, val isLocal: Boolean,
    ) {
        val repeats get() = rule != null || extraDates.isNotEmpty()
        /** Belongs to an account, but its server does not know it yet. */
        val awaitsSync get() = !synced && !isLocal
        val hasExtraDates get() = extraDates.isNotEmpty() || extraRules.isNotEmpty() || rule.orEmpty().trim().contains('\n')
    }

    private fun row(eventId: Long): Row? = query(
        ContentUris.withAppendedId(Events.CONTENT_URI, eventId),
        arrayOf(
            Events.CALENDAR_ID, Events.TITLE, Events.EVENT_LOCATION, Events.DESCRIPTION, Events.ALL_DAY, Events.EVENT_TIMEZONE,
            Events.RRULE, Events.RDATE, Events.EXRULE, Events.EVENT_COLOR, Events.ORIGINAL_ID, Events.ORIGINAL_INSTANCE_TIME,
            Events.ORGANIZER, Events.OWNER_ACCOUNT, Events.GUESTS_CAN_MODIFY, Events.CALENDAR_ACCESS_LEVEL,
            Events.DTSTART, Events.EXDATE, Events.AVAILABILITY, Events.ACCESS_LEVEL, Events._SYNC_ID,
            Events.ACCOUNT_NAME, Events.ACCOUNT_TYPE,
        ),
        "${Events.DELETED} = 0 AND (${Events.STATUS} IS NULL OR ${Events.STATUS} != ${Events.STATUS_CANCELED})",
    ) {
        Row(
            calendarId = getLong(0), title = text(1), location = text(2), description = text(3), allDay = getInt(4) != 0,
            zone = zoneOf(text(5)), rule = text(6).ifBlank { null }, extraDates = text(7).trim(), extraRules = text(8).trim(),
            color = if (isNull(9)) null else opaque(9), seriesId = if (isNull(10)) null else getLong(10),
            originalBegin = if (isNull(11)) null else getLong(11), organizer = text(12), owner = text(13),
            guestsCanModify = getInt(14) != 0, access = getInt(15), start = getLong(16), deletedDates = parseDates(text(17)),
            availability = getInt(18), accessLevel = getInt(19), synced = !isNull(20),
            accountName = text(21), isLocal = text(22) == CalendarContract.ACCOUNT_TYPE_LOCAL,
        )
    }.firstOrNull()

    /** As they are. Android works the occurrences out from what is written, so the times have to go along with every change. */
    private fun storedTimes(eventId: Long): ContentValues = query(
        ContentUris.withAppendedId(Events.CONTENT_URI, eventId),
        arrayOf(Events.EVENT_TIMEZONE, Events.DURATION, Events.RRULE, Events.RDATE, Events.DTSTART, Events.ALL_DAY),
        "${Events.DELETED} = 0",
    ) {
        ContentValues().apply {
            for (column in 0..3) if (!isNull(column)) put(getColumnName(column), getString(column))
            put(Events.DTSTART, getLong(4))
            put(Events.ALL_DAY, getInt(5))
        }
    }.first()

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

    /** Minutes and method of the reminders that clearcal does not show. */
    private fun otherRemindersOf(eventId: Long): List<Pair<Int, Int>> = query(
        Reminders.CONTENT_URI, arrayOf(Reminders.MINUTES, Reminders.METHOD),
        "${Reminders.EVENT_ID} = $eventId AND ${Reminders.METHOD} NOT IN (${Reminders.METHOD_DEFAULT}, ${Reminders.METHOD_ALERT})",
    ) { getInt(0) to getInt(1) }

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
