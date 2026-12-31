package eu.clearcal.app.ui

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.core.DayTime
import eu.clearcal.app.core.Frequency
import eu.clearcal.app.core.MINUTES_PER_DAY
import eu.clearcal.app.core.RepeatEnd
import eu.clearcal.app.core.SimpleRule
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.days
import eu.clearcal.app.core.timeOn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.util.Locale

/** Dates in the language of the app, times by the phone's 12/24-hour setting. */
class Formats(val locale: Locale, val is24Hour: Boolean, val region: Locale) {
    private val time = formatter(if (is24Hour) "Hm" else "hm")
    private val hour = formatter(if (is24Hour) "Hm" else "h")
    private val month = formatter("yMMMM")
    private val date = formatter("yMMMMEEEEd")
    private val plainDate = formatter("yMMMMd")
    private val shortDate = formatter("MMMMEEEEd")
    private val mediumDate = formatter("yMMMEd")

    /** In the digits of the language, as Android writes them into the other texts. */
    fun number(number: Int): String = String.format(locale, "%d", number)

    fun time(time: LocalTime): String = this.time.format(time)
    fun hour(hour: Int): String = this.hour.format(LocalTime.of(hour, 0))
    fun month(day: LocalDate): String = month.format(day)
    fun date(day: LocalDate): String = date.format(day)

    /** Without the weekday. */
    fun plainDate(day: LocalDate): String = plainDate.format(day)

    /** "Tue, 22 Dec 2026" for places with little room. */
    fun mediumDate(day: LocalDate): String = mediumDate.format(day)

    /** With the year only if it is another one than today's. */
    fun date(day: LocalDate, today: LocalDate): String = (if (day.year == today.year) shortDate else date).format(day)
    fun shortWeekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    fun weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)

    private fun formatter(skeleton: String) =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).withDecimalStyle(DecimalStyle.of(locale))
}

val LocalFormats = staticCompositionLocalOf<Formats> { error("No formats") }

@Composable
fun ProvideFormats(viewModel: CalendarViewModel, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val phone = LocalConfiguration.current.locales[0]
    val language = stringResource(R.string.language)
    // Android does not announce a change of the 12/24-hour setting reliably, so it is read again with the time.
    val now by viewModel.now.collectAsStateWithLifecycle()
    val is24Hour = remember(now) { DateFormat.is24HourFormat(context) }
    val formats = remember(context, phone, language, is24Hour) { formatsOf(context) }
    CompositionLocalProvider(LocalFormats provides formats, content = content)
}

fun formatsOf(context: Context): Formats {
    val phone = context.resources.configuration.locales[0]
    val language = context.getString(R.string.language)
    return Formats(
        if (phone.language == language) phone else Locale.forLanguageTag(language), DateFormat.is24HourFormat(context),
        regionOf(context, phone),
    )
}

/** The phone's own first language: one chosen for clearcal alone must not change the start of the week. */
private fun regionOf(context: Context, fallback: Locale): Locale =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java).systemLocales[0] ?: fallback
    } else {
        fallback
    }

/** "09:00 – 10:00", "22:00", "until 01:00" or "All day". */
@Composable
fun timeText(time: DayTime): String {
    val formats = LocalFormats.current
    return when (time) {
        DayTime.WholeDay -> stringResource(R.string.all_day)
        is DayTime.Range -> stringResource(R.string.time_range, formats.time(time.begin), formats.time(time.end))
        is DayTime.From -> formats.time(time.begin)
        is DayTime.Until -> stringResource(R.string.until, formats.time(time.end))
    }
}

/** Date and time of a whole span, on two lines. */
@Composable
fun spanText(span: Span, zone: ZoneId): String {
    val formats = LocalFormats.current
    val days = span.days(zone)
    val severalDays = days.start != days.endInclusive
    return when (span) {
        is Span.AllDay -> {
            val dates = if (severalDays) stringResource(R.string.time_range, formats.date(days.start), formats.date(days.endInclusive))
            else formats.date(days.start)
            dates + "\n" + stringResource(R.string.all_day)
        }
        is Span.Timed -> {
            val begin = span.begin.atZone(zone)
            val end = span.end.atZone(zone)
            if (severalDays) {
                val from = "${formats.date(begin.toLocalDate())}, ${formats.time(begin.toLocalTime())}"
                stringResource(R.string.time_range, from, "\n${formats.date(end.toLocalDate())}, ${formats.time(end.toLocalTime())}")
            } else {
                formats.date(days.start) + "\n" + timeText(span.timeOn(days.start, zone))
            }
        }
    }
}

val Frequency.label: Int
    get() = when (this) {
        Frequency.DAILY -> R.string.repeat_daily
        Frequency.WEEKLY -> R.string.repeat_weekly
        Frequency.MONTHLY -> R.string.repeat_monthly
        Frequency.YEARLY -> R.string.repeat_yearly
    }

/** "Every week until 5 January 2027" */
@Composable
fun ruleText(rule: SimpleRule): String {
    val frequency = stringResource(rule.frequency.label)
    return when (val end = rule.end) {
        RepeatEnd.Never -> frequency
        is RepeatEnd.On -> stringResource(R.string.repeat_until, frequency, LocalFormats.current.plainDate(end.last))
        is RepeatEnd.After -> pluralStringResource(R.plurals.repeat_times, end.count, frequency, end.count)
    }
}

/** "10 minutes before" or, all-day, "The day before at 18:00". */
@Composable
fun reminderText(minutes: Int, allDay: Boolean): String {
    if (allDay) {
        val days = (minutes + MINUTES_PER_DAY - 1) / MINUTES_PER_DAY
        val time = LocalFormats.current.time(LocalTime.ofSecondOfDay((days * MINUTES_PER_DAY - minutes) * 60L))
        return when {
            days == 0 -> stringResource(R.string.reminder_same_day, time)
            days == 1 -> stringResource(R.string.reminder_day_before, time)
            days % 7 == 0 -> pluralStringResource(R.plurals.reminder_weeks_before_at, days / 7, days / 7, time)
            else -> pluralStringResource(R.plurals.reminder_days_before_at, days, days, time)
        }
    }
    val (unit, size) = when {
        minutes == 0 -> return stringResource(R.string.reminder_at_start)
        minutes % (7 * MINUTES_PER_DAY) == 0 -> R.plurals.reminder_weeks to 7 * MINUTES_PER_DAY
        minutes % MINUTES_PER_DAY == 0 -> R.plurals.reminder_days to MINUTES_PER_DAY
        minutes % 60 == 0 -> R.plurals.reminder_hours to 60
        else -> R.plurals.reminder_minutes to 1
    }
    return pluralStringResource(unit, minutes / size, minutes / size)
}

/** Minutes before the begin, or before midnight. Google knows no reminder after the begin, so none on the day itself. */
fun reminderChoices(allDay: Boolean): List<Int> =
    if (allDay) listOf(360, 900, 2340, 9540)
    else listOf(0, 5, 10, 15, 30, 60, 120, MINUTES_PER_DAY, 2 * MINUTES_PER_DAY, 7 * MINUTES_PER_DAY)

/** For short labels in narrow places: smaller rather than cut off when the font is large. */
fun shrinkFrom(size: TextUnit): TextAutoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = size, stepSize = 0.5.sp)
