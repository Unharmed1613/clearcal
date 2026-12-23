package eu.clearcal.app.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

data class WeekRule(val firstDay: DayOfWeek, val fields: WeekFields)

/** [chosen] null follows the region. Weeks that start on Monday count by ISO 8601, others by the region. */
fun weekRule(chosen: DayOfWeek?, locale: Locale): WeekRule {
    val region = WeekFields.of(locale)
    val first = chosen ?: region.firstDayOfWeek
    val fields = if (first == DayOfWeek.MONDAY) WeekFields.ISO else WeekFields.of(first, region.minimalDaysInFirstWeek)
    return WeekRule(first, fields)
}

fun WeekRule.startOfWeek(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(firstDay))

/** Number of the week that contains [day]. */
fun WeekRule.weekNumber(day: LocalDate): Int = day.get(fields.weekOfWeekBasedYear())

/** Always 42 days, so that the list below the grid never jumps. */
fun WeekRule.monthGrid(month: YearMonth): List<LocalDate> {
    val first = startOfWeek(month.atDay(1))
    return List(42) { first.plusDays(it.toLong()) }
}

/** Page numbers for swiping. Days outside the range stay on the outer pages. */
object Pages {
    private val first = LocalDate.of(1900, 1, 1)
    private val last = LocalDate.of(2100, 12, 31)
    private val firstMonth = YearMonth.from(first)

    val monthCount = ChronoUnit.MONTHS.between(firstMonth, YearMonth.from(last)).toInt() + 1
    val dayCount = ChronoUnit.DAYS.between(first, last).toInt() + 1
    val weekCount = dayCount / 7 + 2

    /** Whether the views reach this day. */
    operator fun contains(d: LocalDate) = d in first..last

    fun monthPage(m: YearMonth): Int = ChronoUnit.MONTHS.between(firstMonth, m).toInt().coerceIn(0, monthCount - 1)
    fun month(page: Int): YearMonth = firstMonth.plusMonths(page.toLong())

    fun dayPage(d: LocalDate): Int = ChronoUnit.DAYS.between(first, d).toInt().coerceIn(0, dayCount - 1)
    fun day(page: Int): LocalDate = first.plusDays(page.toLong())

    fun weekPage(d: LocalDate, r: WeekRule): Int =
        ChronoUnit.WEEKS.between(r.startOfWeek(first), r.startOfWeek(d)).toInt().coerceIn(0, weekCount - 1)
    fun weekStart(page: Int, r: WeekRule): LocalDate = r.startOfWeek(first).plusWeeks(page.toLong())
}
