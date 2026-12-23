package eu.clearcal.app.data

import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.SeriesScope
import kotlinx.coroutines.CompletableDeferred
import java.time.Instant

/** Holds one event and writes down what it is asked to do. */
class FakeEvents : EventStore {
    var stored: EventDetails? = null
    var result = SaveResult.SAVED
    var resets = 0

    /** Writing waits for it. */
    var gate: CompletableDeferred<Unit>? = null
    val created = mutableListOf<EventDraft>()
    val updated = mutableListOf<Triple<EventDetails, EventDraft, SeriesScope>>()
    val deleted = mutableListOf<Pair<EventDetails, SeriesScope>>()

    override suspend fun read(eventId: Long, occurrenceBegin: Instant) = stored
    override suspend fun find(eventId: Long, begin: Instant?, now: Instant) = stored
    override suspend fun current(original: EventDetails) = stored
    override suspend fun create(draft: EventDraft): Long? {
        gate?.await()
        if (result != SaveResult.SAVED) return null
        created += draft
        return created.size.toLong()
    }

    override suspend fun update(original: EventDetails, changed: EventDraft, scope: SeriesScope): SaveResult {
        if (stored == null) return SaveResult.GONE
        updated += Triple(original, changed, scope)
        return result
    }

    override suspend fun delete(original: EventDetails, scope: SeriesScope): SaveResult {
        gate?.await()
        deleted += original to scope
        return result
    }

    var colors = mapOf<Long, List<Int>>()
    override suspend fun eventColors(calendarId: Long) = colors[calendarId].orEmpty()

    override suspend fun resetCount(original: EventDetails, changed: EventDraft?, scope: SeriesScope) =
        if (scope == SeriesScope.THIS) 0 else resets
}
