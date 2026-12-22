package eu.clearcal.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.YearMonth
import java.util.Locale

class WeeksTest {
    @Test fun `region decides unless chosen`() {
        assertEquals(MONDAY, weekRule(null, Locale.GERMANY).firstDay)
        assertEquals(SUNDAY, weekRule(null, Locale.US).firstDay)
        assertEquals(MONDAY, weekRule(MONDAY, Locale.US).firstDay)
    }

    @Test fun `ISO weeks at the turn of the year`() {
        val r = weekRule(null, Locale.GERMANY)
        assertEquals(52, r.weekNumber(d("2026-12-22")))
        assertEquals(53, r.weekNumber(d("2027-01-03")))
        assertEquals(1, r.weekNumber(d("2027-01-04")))
    }

    @Test fun `Monday start counts ISO weeks even in the US`() =
        assertEquals(53, weekRule(MONDAY, Locale.US).weekNumber(d("2026-12-28")))

    @Test fun `US weeks`() {
        val r = weekRule(null, Locale.US)
        assertEquals(52, r.weekNumber(d("2026-12-20")))
        assertEquals(1, r.weekNumber(d("2026-12-27")))
    }

    @Test fun `month grid`() {
        val g = weekRule(null, Locale.GERMANY).monthGrid(YearMonth.of(2026, 12))
        assertEquals(42, g.size)
        assertEquals(d("2026-11-30"), g.first())
        assertEquals(d("2027-01-10"), g.last())
    }

    @Test fun `pages go there and back`() {
        for (day in listOf(d("1900-01-01"), d("2026-12-22"), d("2100-12-31"))) {
            val month = Pages.monthPage(YearMonth.from(day))
            assertEquals(YearMonth.from(day), Pages.month(month))
            assertTrue(month in 0 until Pages.monthCount)
            assertEquals(day, Pages.day(Pages.dayPage(day)))
            assertTrue(Pages.dayPage(day) in 0 until Pages.dayCount)
            for (first in listOf(MONDAY, SATURDAY, SUNDAY)) {
                val r = weekRule(first, Locale.GERMANY)
                val week = Pages.weekPage(day, r)
                assertEquals(r.startOfWeek(day), Pages.weekStart(week, r))
                assertTrue(week in 0 until Pages.weekCount)
            }
        }
    }

    @Test fun `days outside the range stay on the outer pages`() {
        val r = weekRule(MONDAY, Locale.GERMANY)
        assertEquals(0, Pages.dayPage(d("1899-12-31")))
        assertEquals(0, Pages.weekPage(d("1850-01-01"), r))
        assertEquals(Pages.monthCount - 1, Pages.monthPage(YearMonth.of(2150, 1)))
    }
}
