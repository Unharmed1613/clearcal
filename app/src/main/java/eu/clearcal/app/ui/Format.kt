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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.core.DayTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Dates in the language of the app, times by the phone's 12/24-hour setting. */
class Formats(val locale: Locale, is24Hour: Boolean, val region: Locale) {
    private val time = formatter(if (is24Hour) "Hm" else "hm")
    private val hour = formatter(if (is24Hour) "Hm" else "h")
    private val month = formatter("yMMMM")
    private val date = formatter("yMMMMEEEEd")
    private val shortDate = formatter("MMMMEEEEd")

    fun time(time: LocalTime): String = this.time.format(time)
    fun hour(hour: Int): String = this.hour.format(LocalTime.of(hour, 0))
    fun month(day: LocalDate): String = month.format(day)
    fun date(day: LocalDate): String = date.format(day)

    /** With the year only if it is another one than today's. */
    fun date(day: LocalDate, today: LocalDate): String = (if (day.year == today.year) shortDate else date).format(day)
    fun shortWeekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    fun weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)

    private fun formatter(skeleton: String) =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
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
    val formats = remember(phone, language, is24Hour) {
        Formats(if (phone.language == language) phone else Locale.forLanguageTag(language), is24Hour, regionOf(context, phone))
    }
    CompositionLocalProvider(LocalFormats provides formats, content = content)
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

/** For short labels in narrow places: smaller rather than cut off when the font is large. */
fun shrinkFrom(size: TextUnit): TextAutoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = size, stepSize = 0.5.sp)
