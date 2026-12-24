package eu.clearcal.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import eu.clearcal.app.Now
import eu.clearcal.app.data.PhoneCalendarSource
import eu.clearcal.app.data.reminderState
import eu.clearcal.app.data.settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.time.ZoneId

/** Shows what is due. Nothing happens without calendar access. */
suspend fun checkReminders(context: Context) {
    val app = context.applicationContext
    try {
        ReminderCheck(PhoneCalendarSource(app), app.settings(), app.reminderState(), EventNotifier(app)) {
            Now(Instant.now(), ZoneId.systemDefault())
        }.run()
    } catch (e: IOException) {
        // The phone cannot store the time of the check, for example without free space.
        Log.w("clearcal", "Reminders not checked", e)
    }
}

/**
 * Woken by the calendar provider when a reminder is due, and after a restart. Any app can send these broadcasts, so they only
 * trigger the check and nothing in them is read.
 */
class EventReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                checkReminders(context)
            } finally {
                result.finish()
            }
        }
    }
}
