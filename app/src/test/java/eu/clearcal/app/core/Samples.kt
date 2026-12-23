package eu.clearcal.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")

fun d(text: String): LocalDate = LocalDate.parse(text)

fun ms(text: String): Long = Instant.parse(text).toEpochMilli()

/** A timed span given in Berlin local time. */
fun timed(begin: String, end: String): Span = spanOf(berlin(begin), berlin(end), allDay = false)

fun allDay(first: String, last: String = first): Span = Span.AllDay(d(first), d(last))

fun occ(span: Span, title: String = "", calendarId: Long = 1): Occurrence =
    Occurrence(1, calendarId, title, "", color = 0, calendarColor = calendarId.toInt() * 10, span = span)

private fun berlin(text: String) = LocalDateTime.parse(text).atZone(BERLIN).toInstant().toEpochMilli()

fun draft(
    span: Span = timed("2026-12-22T15:00", "2026-12-22T16:00"), title: String = "", rule: String? = null, zone: ZoneId = BERLIN,
) = EventDraft(1, title, "", "", span, zone, rule, emptyList(), null)

fun details(draft: EventDraft = draft(), seriesId: Long? = null, hasGuests: Boolean = false, hasExtraDates: Boolean = false) =
    EventDetails(
        1, draft.span.beginInstant, draft, writable = true, isSeries = draft.rule != null || seriesId != null, seriesId = seriesId,
        originalBegin = seriesId?.let { draft.span.beginInstant }, hasGuests = hasGuests, hasExtraDates = hasExtraDates,
    )
