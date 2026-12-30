package eu.clearcal.app.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId

class AgendaTest {
    private val from = d("2026-12-22")
    private val to = d("2026-12-25")

    private fun task(title: String, due: String, time: String? = null) =
        Task(title.hashCode().toLong(), title, d(due), time?.let(LocalTime::parse), color = 0, seenDue = 0)

    private val events = mapOf(d("2026-12-24") to listOf(occ(allDay("2026-12-24"), "Eve")))

    private fun List<AgendaDay>.text() =
        map { day -> "${day.day.dayOfMonth}:" + (day.tasks.map { it.title } + day.occurrences.map { it.title }).joinToString(",") }

    @Test fun `days without anything are left out`() =
        assertEquals(listOf("24:Eve"), agendaDays(events, emptyList(), from, to, showEmpty = false).text())

    @Test fun `empty days are filled in up to the end when wanted`() =
        assertEquals(listOf("22:", "23:", "24:Eve", "25:"), agendaDays(events, emptyList(), from, to, showEmpty = true).text())

    @Test fun `a task makes a day of its own, by time, without time first`() {
        val tasks = listOf(task("Late", "2026-12-23", "18:00"), task("Any", "2026-12-23"), task("Early", "2026-12-23", "08:00"))
        assertEquals(listOf("23:Any,Early,Late", "24:Eve"), agendaDays(events, tasks, from, to, showEmpty = false).text())
    }

    @Test fun `overdue tasks stand under the first day, the oldest first, later ones are left out`() {
        val tasks = listOf(task("Today", "2026-12-22"), task("Old", "2026-12-01"), task("Far", "2026-12-26"))
        assertEquals(listOf("22:Old,Today", "24:Eve"), agendaDays(events, tasks, from, to, showEmpty = false).text())
    }

    @Test fun `a day has a heading and at least one row`() {
        val days = agendaDays(events, listOf(task("A", "2026-12-24")), from, to, showEmpty = true)
        assertEquals(listOf(2, 2, 3, 2), days.map { it.items })
    }

    @Test fun `a due day without a time is the same day everywhere`() {
        val due = ms("2026-12-23T00:00:00Z")
        for (zone in listOf("America/New_York", "Asia/Tokyo")) {
            assertEquals(d("2026-12-23") to null, dueOf(due, isAllDay = true, ZoneId.of(zone)))
        }
        assertEquals(d("2026-12-23") to LocalTime.of(1, 0), dueOf(due, isAllDay = false, BERLIN))
    }
}
