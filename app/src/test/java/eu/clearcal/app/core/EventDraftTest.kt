package eu.clearcal.app.core

import eu.clearcal.app.core.DraftField.CALENDAR
import eu.clearcal.app.core.DraftField.COLOR
import eu.clearcal.app.core.DraftField.DESCRIPTION
import eu.clearcal.app.core.DraftField.LOCATION
import eu.clearcal.app.core.DraftField.REMINDERS
import eu.clearcal.app.core.DraftField.RULE
import eu.clearcal.app.core.DraftField.TIME
import eu.clearcal.app.core.DraftField.TITLE
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class EventDraftTest {
    private val original = draft(title = "Dentist")

    @Test fun `every field is compared`() {
        assertEquals(emptySet<DraftField>(), changedFields(original, original.copy()))
        val all = EventDraft(2, "a", "b", "c", allDay("2026-12-24"), ZoneId.of("UTC"), "FREQ=DAILY", listOf(5), 7)
        assertEquals(setOf(CALENDAR, TITLE, LOCATION, DESCRIPTION, TIME, RULE, REMINDERS, COLOR), changedFields(original, all))
        assertEquals(setOf(TIME), changedFields(original, original.copy(zone = ZoneId.of("UTC"))))
    }

    @Test fun `a field changed elsewhere is reported`() =
        assertEquals(setOf(TITLE), clashingFields(original, original.copy(title = "Theirs"), original.copy(title = "Mine")))

    @Test fun `the same change on both sides is no clash`() = assertEquals(
        emptySet<DraftField>(), clashingFields(original, original.copy(title = "Same"), original.copy(title = "Same")),
    )

    @Test fun `a change elsewhere to another field is kept`() {
        val stored = original.copy(location = "Berlin")
        val changed = original.copy(title = "Mine")
        assertEquals(emptySet<DraftField>(), clashingFields(original, stored, changed))
        assertEquals(original.copy(title = "Mine", location = "Berlin"), merge(original, stored, changed))
    }

    @Test fun `merge takes every changed field`() {
        val all = EventDraft(2, "a", "b", "c", allDay("2026-12-24"), ZoneId.of("UTC"), "FREQ=DAILY", listOf(5), 7)
        assertEquals(all, merge(original, original.copy(title = "Theirs"), all))
        assertEquals(all, merge(original, all, original))
    }
}
