package eu.clearcal.app.data

import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.ReminderSource
import eu.clearcal.app.core.Task
import eu.clearcal.app.core.days
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FakeSource : CalendarSource {
    override val changes = MutableStateFlow(0).let { state -> Changes(state) }
    var calendars = emptyList<PhoneCalendar>()
    var occurrences = emptyList<Occurrence>()
    var reminders: List<ReminderSource>? = emptyList()
    var planned = 0
    override suspend fun reminders(from: Instant, zone: ZoneId) = reminders
    override suspend fun planNextReminder() {
        planned++
    }
    override suspend fun calendars() = calendars
    override suspend fun occurrences(from: LocalDate, to: LocalDate, zone: ZoneId) =
        occurrences.filter { val days = it.span.days(zone); days.start <= to && days.endInclusive >= from }

    class Changes(private val state: MutableStateFlow<Int>) : Flow<Unit> by state.map({ }) {
        fun update(change: (Int) -> Int) = state.update(change)
    }
}

class FakeTasks : TaskSource {
    val version = MutableStateFlow(0)
    override val changes: Flow<Unit> = version.map { }
    var app: String? = "eu.cleartasks.app"
    var allowed = true
    var tasks = emptyList<Task>()
    var refuses = false
    override fun app() = app
    override fun permissions() = emptyArray<String>()
    override fun isAllowed() = allowed
    override suspend fun tasks(zone: ZoneId) = tasks
    override suspend fun complete(task: Task): Boolean {
        if (refuses) return false
        tasks = tasks - task
        return true
    }
}

class FakeStore : SettingsStore {
    override val settings = MutableStateFlow(Settings())
    var failure: IOException? = null
    override suspend fun update(change: (Settings) -> Settings) {
        failure?.let { throw it }
        settings.update(change)
    }
}
