package eu.clearcal.app.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CalendarContract
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import eu.clearcal.app.MainActivity
import eu.clearcal.app.R
import eu.clearcal.app.core.DayTime
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.beginInstant
import eu.clearcal.app.core.days
import eu.clearcal.app.core.timeOn
import eu.clearcal.app.ui.Formats
import eu.clearcal.app.ui.formatsOf
import java.time.LocalDate
import java.time.ZoneId

private const val CHANNEL = "event_reminders"

fun canNotify(context: Context): Boolean {
    val manager = NotificationManagerCompat.from(context)
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannelCompat(CHANNEL)?.importance != NotificationManagerCompat.IMPORTANCE_NONE
}

class EventNotifier(private val context: Context) : Notifier {
    private val manager = NotificationManagerCompat.from(context)

    override fun show(occurrence: Occurrence) {
        val refused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (refused) return
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.event_reminders)).build(),
        )
        val text = listOf(timeText(occurrence), occurrence.location.trim()).filter(String::isNotEmpty).joinToString("\n")
        val key = "${occurrence.eventId}/${occurrence.span.beginInstant.toEpochMilli()}"
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(occurrence.color)
            .setContentTitle(occurrence.title.ifBlank { context.getString(R.string.no_title) })
            .setContentText(text.replace("\n", ", "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(opening(occurrence, key))
            .setAutoCancel(true)
            .build()
        manager.notify(key, 0, notification)
    }

    private fun opening(occurrence: Occurrence, key: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW)
            // The begin in the address keeps the occurrences apart. Otherwise Android would only bring back the page of the last one.
            .setData(
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, occurrence.eventId).buildUpon()
                    .appendQueryParameter("begin", "${occurrence.span.beginInstant.toEpochMilli()}").build(),
            )
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, occurrence.span.beginInstant.toEpochMilli())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context, key.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** "15:00 – 16:00", with the day unless it is today. */
    private fun timeText(occurrence: Occurrence): String {
        val zone = ZoneId.systemDefault()
        val formats = formatsOf(context)
        val today = LocalDate.now(zone)
        val first = occurrence.span.days(zone).start
        val time = when (val time = occurrence.span.timeOn(first, zone)) {
            is DayTime.From -> formats.time(time.begin)
            is DayTime.Range -> context.getString(R.string.time_range, formats.time(time.begin), formats.time(time.end))
            is DayTime.Until, DayTime.WholeDay -> context.getString(R.string.all_day)
        }
        return if (first == today) time else "${day(first, today, formats)}, $time"
    }

    private fun day(day: LocalDate, today: LocalDate, formats: Formats) =
        if (day == today.plusDays(1)) context.getString(R.string.tomorrow) else formats.date(day, today)
}
