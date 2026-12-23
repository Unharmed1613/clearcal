package eu.clearcal.app.ui

import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.data.defaultCalendar
import eu.clearcal.app.data.shows
import eu.clearcal.app.core.weekRule
import eu.clearcal.app.ui.theme.LocalClearColors
import java.time.DayOfWeek

/** Which calendars are shown, the settings of the views and the license. */
@Composable
fun CalendarsScreen(viewModel: CalendarViewModel, onBack: () -> Unit) {
    val colors = LocalClearColors.current
    val settings = viewModel.settings.collectAsStateWithLifecycle().value
    val calendars by viewModel.calendars.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(colors.page).safeDrawingPadding()) {
        PageBar(stringResource(R.string.calendars), onBack)
        if (settings == null) return@Column
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (calendars.isEmpty()) Note(stringResource(R.string.no_calendars))
            for ((account, own) in calendars.groupBy { it.accountType to it.accountName }) {
                val (type, name) = account
                Section(if (type == CalendarContract.ACCOUNT_TYPE_LOCAL) stringResource(R.string.on_this_phone) else name)
                for (calendar in own) {
                    SwitchRow(settings.shows(calendar), { viewModel.setCalendarShown(calendar.id, it) }) {
                        CalendarDot(calendar.color)
                        Text(
                            calendar.name, Modifier.weight(1f).padding(horizontal = 16.dp), color = colors.heading,
                            fontSize = 16.sp, lineHeight = 21.sp,
                        )
                    }
                }
            }
            val writable = calendars.filter { it.writable }
            val target = settings.defaultCalendar(calendars)
            if (target != null) {
                Section(stringResource(R.string.new_events))
                ChoiceRow(stringResource(R.string.calendar), target.name, writable, { it.name }, { viewModel.setDefaultCalendar(it.id) }) {
                    CalendarDot(it.color)
                }
                val access = rememberNotificationAccess()
                DefaultReminder(R.string.reminder_timed, settings.timedReminder, false) {
                    viewModel.setTimedReminder(it)
                    if (it != null) access.request()
                }
                DefaultReminder(R.string.reminder_all_day, settings.allDayReminder, true) {
                    viewModel.setAllDayReminder(it)
                    if (it != null) access.request()
                }
                if (!access.isAllowed) NotificationsOffHint()
                if (rememberHasGoogleCalendar()) GoogleCalendarHint()
            }
            Section(stringResource(R.string.settings))
            WeekStart(settings.weekStart, viewModel::setWeekStart)
            SwitchRow(settings.showWeekNumbers, viewModel::setShowWeekNumbers) {
                Text(
                    stringResource(R.string.week_numbers), Modifier.weight(1f).padding(end = 16.dp), color = colors.heading,
                    fontSize = 16.sp, lineHeight = 21.sp,
                )
            }
            val context = LocalContext.current
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
            Note(stringResource(R.string.info_text, version))
        }
    }
}

@Composable
private fun WeekStart(chosen: DayOfWeek?, onChoose: (DayOfWeek?) -> Unit) {
    val formats = LocalFormats.current
    val region = stringResource(R.string.week_start_region, formats.weekday(weekRule(null, formats.region).firstDay))
    val days = listOf(null, DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    ChoiceRow(stringResource(R.string.week_starts_on), chosen?.let(formats::weekday) ?: region, days, { it?.let(formats::weekday) ?: region }, onChoose)
}

@Composable
private fun DefaultReminder(label: Int, chosen: Int?, allDay: Boolean, onChoose: (Int?) -> Unit) {
    val none = stringResource(R.string.none)
    ChoiceRow(
        stringResource(label), chosen?.let { reminderText(it, allDay) } ?: none, listOf(null) + reminderChoices(allDay),
        { it?.let { minutes -> reminderText(minutes, allDay) } ?: none }, onChoose,
    )
}
