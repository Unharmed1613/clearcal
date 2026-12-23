package eu.clearcal.app.core

import java.io.Serializable
import java.time.Instant
import java.time.ZoneId

/** An event as the form edits it. */
data class EventDraft(
    val calendarId: Long,
    val title: String,
    val location: String,
    val description: String,
    val span: Span,
    val zone: ZoneId,
    val rule: String?,
    /** Minutes before the begin, sorted. */
    val reminders: List<Int>,
    /** null: the color of the calendar. */
    val color: Int?,
) : Serializable

/** One occurrence as stored. */
data class EventDetails(
    val eventId: Long,
    val occurrenceBegin: Instant,
    val draft: EventDraft,
    val writable: Boolean,
    /** Also true for a changed occurrence. */
    val isSeries: Boolean,
    /** Set only for an occurrence that was changed on its own. */
    val seriesId: Long?,
    /** With [seriesId]: where the rule had put it, the cut for "following". */
    val originalBegin: Instant?,
    val hasGuests: Boolean,
    /** RDATE, EXRULE or several RRULEs. */
    val hasExtraDates: Boolean,
) : Serializable {
    /** The other calendar gets a copy, and guests, extra dates and the tie to a series would be missing there. */
    val canChangeCalendar: Boolean get() = !hasGuests && !hasExtraDates && seriesId == null
}

/** TIME is span and zone. */
enum class DraftField { CALENDAR, TITLE, LOCATION, DESCRIPTION, TIME, RULE, REMINDERS, COLOR }

private fun EventDraft.value(field: DraftField): Any? = when (field) {
    DraftField.CALENDAR -> calendarId
    DraftField.TITLE -> title
    DraftField.LOCATION -> location
    DraftField.DESCRIPTION -> description
    DraftField.TIME -> span to zone
    DraftField.RULE -> rule
    DraftField.REMINDERS -> reminders
    DraftField.COLOR -> color
}

fun changedFields(old: EventDraft, new: EventDraft): Set<DraftField> =
    DraftField.entries.filter { old.value(it) != new.value(it) }.toSet()

/** Fields the user changed that meanwhile got another value elsewhere. */
fun clashingFields(original: EventDraft, stored: EventDraft, changed: EventDraft): Set<DraftField> =
    changedFields(original, changed) intersect changedFields(original, stored) intersect changedFields(stored, changed)

/** [stored] with the fields the user changed. */
fun merge(original: EventDraft, stored: EventDraft, changed: EventDraft): EventDraft {
    val mine = changedFields(original, changed)
    fun from(field: DraftField) = if (field in mine) changed else stored
    return EventDraft(
        calendarId = from(DraftField.CALENDAR).calendarId,
        title = from(DraftField.TITLE).title,
        location = from(DraftField.LOCATION).location,
        description = from(DraftField.DESCRIPTION).description,
        span = from(DraftField.TIME).span,
        zone = from(DraftField.TIME).zone,
        rule = from(DraftField.RULE).rule,
        reminders = from(DraftField.REMINDERS).reminders,
        color = from(DraftField.COLOR).color,
    )
}
