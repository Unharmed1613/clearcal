package eu.clearcal.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import eu.clearcal.app.core.PhoneCalendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.DayOfWeek
import java.io.File

class SettingsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.store(name: String) = PreferenceDataStoreFactory.create(scope = backgroundScope) {
        File(folder.root, "$name.preferences_pb")
    }

    @Test fun `settings survive a round trip`() = runTest {
        val store = DataStoreSettings(store("settings"), store("device"))
        assertEquals(Settings(), store.settings.first())
        val all = Settings(ViewKind.AGENDA, DayOfWeek.SATURDAY, showWeekNumbers = false, hiddenCalendars = setOf(3, 7), 3, 10, 900, true, mapOf(3L to -7, 7L to 9), showEmptyDays = true, showTasks = true, assistantAccess = true)
        store.update { all }
        assertEquals(all, store.settings.first())
    }

    @Test fun `region and an empty choice can be set again`() = runTest {
        val store = DataStoreSettings(MemoryStore(), MemoryStore())
        store.update { it.copy(weekStart = DayOfWeek.MONDAY, hiddenCalendars = setOf(3)) }
        store.update { it.copy(weekStart = null, hiddenCalendars = emptySet()) }
        assertEquals(Settings(hiddenCalendars = emptySet()), store.settings.first())
    }

    @Test fun `unknown stored view falls back to MONTH`() = runTest {
        val settings = store("settings")
        settings.edit { it[stringPreferencesKey("last_view")] = "YEAR" }
        assertEquals(ViewKind.MONTH, DataStoreSettings(settings, store("device")).settings.first().lastView)
    }

    @Test fun `hidden calendars go to the device store only`() = runTest {
        val settings = store("settings")
        val device = store("device")
        DataStoreSettings(settings, device).update { it.copy(hiddenCalendars = setOf(3)) }
        assertTrue(settings.data.first().asMap().isEmpty())
        assertEquals(1, device.data.first().asMap().size)
    }

    @Test fun `the default calendar is kept in the device store`() = runTest {
        val settings = store("settings")
        val device = store("device")
        DataStoreSettings(settings, device).update { it.copy(defaultCalendar = 7) }
        assertTrue(settings.data.first().asMap().isEmpty())
        assertEquals(7L, DataStoreSettings(settings, device).settings.first().defaultCalendar)
    }

    @Test fun `calendar colors are kept in the device store`() = runTest {
        val settings = store("settings")
        val device = store("device")
        DataStoreSettings(settings, device).update { it.copy(calendarColors = mapOf(7L to 0xFF2E7D32.toInt())) }
        assertTrue(settings.data.first().asMap().isEmpty())
        assertEquals(mapOf(7L to 0xFF2E7D32.toInt()), DataStoreSettings(settings, device).settings.first().calendarColors)
    }

    @Test fun `new events go to the chosen calendar, else to the first shown one that can be written`() {
        fun calendar(id: Long, writable: Boolean = true, visible: Boolean = true) = PhoneCalendar(id, "", "", "", 0, visible, writable)
        val all = listOf(calendar(1, writable = false), calendar(2, visible = false), calendar(3), calendar(4))
        assertEquals(4L, Settings(defaultCalendar = 4).defaultCalendar(all)?.id)
        assertEquals(3L, Settings(defaultCalendar = 1).defaultCalendar(all)?.id)
        assertEquals(3L, Settings(defaultCalendar = 99).defaultCalendar(all)?.id)
        assertEquals(4L, Settings(hiddenCalendars = setOf(3, 2)).defaultCalendar(all)?.id)
        assertEquals(2L, Settings(hiddenCalendars = setOf(2, 3, 4)).defaultCalendar(all)?.id)
        assertEquals(null, Settings().defaultCalendar(all.take(1)))
    }

    @Test fun `a default reminder can be taken back`() = runTest {
        val store = DataStoreSettings(MemoryStore(), MemoryStore())
        store.update { it.copy(timedReminder = 0, allDayReminder = 360, defaultCalendar = 2) }
        assertEquals(Settings(timedReminder = 0, allDayReminder = 360, defaultCalendar = 2), store.settings.first())
        store.update { it.copy(timedReminder = null, allDayReminder = null, defaultCalendar = null) }
        assertEquals(Settings(), store.settings.first())
    }
}

/** On Windows the file store of a unit test cannot replace its file, so a second write needs this one. */
private class MemoryStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}
