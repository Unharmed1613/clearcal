package eu.clearcal.app

import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearcal.app.core.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class IntentRequestTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = Now(instant("2026-12-22T14:20"), zone)

    private fun instant(text: String): Instant = LocalDateTime.parse(text).atZone(zone).toInstant()
    private fun millis(text: String) = instant(text).toEpochMilli()
    private fun event(action: String) = Intent(action, ContentUris.withAppendedId(Events.CONTENT_URI, 42))
    private fun insert() = Intent(Intent.ACTION_INSERT, Events.CONTENT_URI)
    private fun draft(intent: Intent) = (readIntent(intent, now) as IntentRequest.NewEvent).prefilled

    @Test fun viewAndEditEventWithAndWithoutBeginTime() {
        val begin = instant("2026-12-29T15:00")
        assertEquals(IntentRequest.ShowEvent(42, null), readIntent(event(Intent.ACTION_VIEW), now))
        assertEquals(IntentRequest.EditEvent(42, null), readIntent(event(Intent.ACTION_EDIT), now))
        fun Intent.at() = putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin.toEpochMilli())
        assertEquals(IntentRequest.ShowEvent(42, begin), readIntent(event(Intent.ACTION_VIEW).at(), now))
        assertEquals(IntentRequest.EditEvent(42, begin), readIntent(event(Intent.ACTION_EDIT).at(), now))
    }

    @Test fun viewTime() {
        fun time(path: String) = Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time$path"))
        assertEquals(IntentRequest.ShowDay(LocalDate.of(2026, 12, 22)), readIntent(time("/1797952500000"), now))
        assertEquals(IntentRequest.ShowDay(now.today), readIntent(time(""), now))
        assertEquals(IntentRequest.ShowDay(now.today), readIntent(time("/soon"), now))
        // The views end somewhere.
        assertEquals(IntentRequest.ShowDay(now.today), readIntent(time("/${Long.MAX_VALUE}"), now))
    }

    @Test fun insertWithAllFields() {
        val draft = draft(
            insert().putExtra(Events.TITLE, "Meet at 9").putExtra(Events.EVENT_LOCATION, "Main Street 1").putExtra(Events.DESCRIPTION, "Bring it")
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, millis("2026-12-29T15:00"))
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, millis("2026-12-29T17:30")).putExtra(Events.RRULE, "FREQ=WEEKLY"),
        )!!
        assertEquals(listOf("Meet at 9", "Main Street 1", "Bring it", "FREQ=WEEKLY"), listOf(draft.title, draft.location, draft.description, draft.rule))
        assertEquals(Span.Timed(instant("2026-12-29T15:00"), instant("2026-12-29T17:30")), draft.span)
        assertEquals(zone, draft.zone)
    }

    @Test fun insertAllDay() {
        fun span(begin: Long, end: Long?) = draft(
            insert().putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                .apply { if (end != null) putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end) },
        )!!.span
        val first = LocalDate.of(2026, 12, 29)
        // Some apps hand over midnight in UTC, others midnight on the phone. The end is not part of the event.
        val utc = first.toEpochDay() * 86_400_000
        assertEquals(Span.AllDay(first, first), span(utc, utc + 86_400_000))
        assertEquals(Span.AllDay(first, first.plusDays(1)), span(millis("2026-12-29T00:00"), millis("2026-12-31T00:00")))
        assertEquals(Span.AllDay(first, first), span(millis("2026-12-29T00:00"), null))
    }

    @Test fun insertWithATitleOnlyStartsAtTheNextFullHour() {
        val draft = draft(insert().putExtra(Events.TITLE, "Dentist"))!!
        assertEquals(Span.Timed(instant("2026-12-22T15:00"), instant("2026-12-22T16:00")), draft.span)
    }

    @Test fun insertWithNothing() {
        assertEquals(IntentRequest.NewEvent(null), readIntent(insert(), now))
        assertEquals(IntentRequest.NewEvent(null), readIntent(Intent(Intent.ACTION_EDIT).setType("vnd.android.cursor.dir/event"), now))
    }

    @Test fun brokenExtrasDoNotCrash() {
        val begin = millis("2026-12-29T15:00")
        val hour = Span.Timed(instant("2026-12-29T15:00"), instant("2026-12-29T16:00"))
        val backwards = insert().putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin - 1)
        assertEquals(hour, draft(backwards)!!.span)
        assertEquals(IntentRequest.NewEvent(null), readIntent(insert().putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, "tomorrow"), now))
        assertEquals(IntentRequest.NewEvent(null), readIntent(insert().putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, Long.MAX_VALUE), now))
        for (rule in listOf("nonsense", "FREQ=SOMETIMES", "FREQ=WEEKLY;INTERVAL=many", "FREQ=WEEKLY\nFREQ=DAILY")) {
            val draft = draft(insert().putExtra(Events.TITLE, "Dentist").putExtra(Events.RRULE, rule))!!
            assertNull(rule, draft.rule)
        }
        assertEquals(IntentRequest.ShowEvent(42, null), readIntent(event(Intent.ACTION_VIEW).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, "x"), now))
    }

    @Test fun endlessTextIsCut() {
        val draft = draft(insert().putExtra(Events.TITLE, "a".repeat(500_000)).putExtra(Events.DESCRIPTION, "b".repeat(500_000)))!!
        assertEquals(10_000 to 10_000, draft.title.length to draft.description.length)
    }

    @Test fun theBeginInTheAddressOfANotificationDoesNotMatter() = assertEquals(
        IntentRequest.ShowEvent(42, null),
        readIntent(Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/events/42?begin=1")), now),
    )

    @Test fun unknownIntentIsNull() {
        for (intent in listOf(
            Intent(), Intent(Intent.ACTION_MAIN), Intent(Intent.ACTION_VIEW), Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org/events/1")),
            Intent(Intent.ACTION_VIEW, Uri.parse("mailto:nobody")), Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/events/x")),
        )) assertNull("$intent", readIntent(intent, now))
    }

    @Test fun otherAppsFindClearcal() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val time = Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/1797952500000"))
        for (intent in listOf(
            event(Intent.ACTION_VIEW), event(Intent.ACTION_EDIT), insert(), time, Intent(time).setDataAndType(time.data, "time/epoch"),
            Intent(Intent.ACTION_INSERT).setType("vnd.android.cursor.dir/event"), Intent(Intent.ACTION_EDIT).setType("vnd.android.cursor.dir/event"),
        )) assertNotNull("$intent", context.packageManager.resolveActivity(intent.setPackage(context.packageName), 0))
    }
}
