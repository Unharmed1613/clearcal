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
