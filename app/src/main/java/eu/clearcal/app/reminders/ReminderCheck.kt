package eu.clearcal.app.reminders

import eu.clearcal.app.Now
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.dueReminders
import eu.clearcal.app.data.CalendarSource
import eu.clearcal.app.data.SettingsStore
import eu.clearcal.app.data.colored
import eu.clearcal.app.data.shows
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant

interface ReminderState {
    /** Everything due up to then was shown. null: never checked. */
    suspend fun checked(): Instant?
    suspend fun setChecked(time: Instant)
}

fun interface Notifier {
    fun show(occurrence: Occurrence)
}

/** Shows what became due since the last check, whoever woke clearcal. */
class ReminderCheck(
    private val source: CalendarSource,
    private val settings: SettingsStore,
    private val state: ReminderState,
    private val notifier: Notifier,
    private val clock: () -> Now,
) {
    suspend fun run() = running.withLock {
        try {
            check()
        } finally {
            // Android plans only the next reminder and does not go on by itself once it was due.
            source.planNextReminder()
        }
    }

    private suspend fun check() {
        val now = clock()
        val checked = state.checked()
        // The first check ever.
        if (checked == null) return state.setChecked(now.time)
        val from = when {
            checked <= now.time -> checked
            // The phone corrects its clock by seconds all the time. What is due until then was shown.
            checked <= now.time + RECENT -> return
            // The clock was set back, and maybe the reminder that is due now noticed it first.
            else -> now.time - RECENT
        }
        val sources = source.reminders(from, now.zone) ?: return
        val shown = settings.settings.first()
        val hidden = source.calendars().filterNot(shown::shows).map { it.id }.toSet()
        for (occurrence in dueReminders(sources, from, now.time, now.zone)) {
            if (occurrence.calendarId !in hidden) notifier.show(shown.colored(occurrence))
        }
        state.setChecked(now.time)
    }

    private companion object {
        /** One for the whole app: Android's broadcast and the opened app may come at the same moment. */
        val running = Mutex()
        val RECENT: Duration = Duration.ofMinutes(5)
    }
}
