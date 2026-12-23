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
        val now = clock()
        val checked = state.checked()
        // The first check ever, or the clock was set back.
        if (checked == null || checked > now.time) return@withLock state.setChecked(now.time)
        val sources = source.reminders(checked, now.zone) ?: return@withLock
        val shown = settings.settings.first()
        val hidden = source.calendars().filterNot(shown::shows).map { it.id }.toSet()
        for (occurrence in dueReminders(sources, checked, now.time, now.zone)) {
            if (occurrence.calendarId !in hidden) notifier.show(shown.colored(occurrence))
        }
        state.setChecked(now.time)
    }

    private companion object {
        /** One for the whole app: Android's broadcast and the opened app may come at the same moment. */
        val running = Mutex()
    }
}
