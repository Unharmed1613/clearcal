package eu.clearcal.app.ui

import android.os.Build
import android.provider.CalendarContract
import androidx.annotation.RequiresApi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.ai.canOfferToAssistants
import eu.clearcal.app.ai.offerToAssistants
import eu.clearcal.app.core.PALETTE
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.weekRule
import eu.clearcal.app.data.defaultCalendar
import eu.clearcal.app.data.shows
import eu.clearcal.app.ui.theme.LocalClearColors
import java.time.DayOfWeek

/** In English only. It opens in the browser, so clearcal needs no internet permission for it. */
private const val PRIVACY_URL = "https://clearapps.eu/clearcal/privacy.html"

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
                    SwitchRow(settings.shows(calendar), { viewModel.setCalendarShown(calendar.id, it) }, quiet = true) {
                        ColorButton(calendar, calendar.id in settings.calendarColors) { viewModel.setCalendarColor(calendar.id, it) }
                        Text(
                            calendar.name, Modifier.weight(1f).padding(end = 16.dp), color = colors.heading,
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
            SwitchRow(settings.showWeekNumbers, viewModel::setShowWeekNumbers) { SwitchLabel(R.string.week_numbers) }
            SwitchRow(settings.showEmptyDays, viewModel::setShowEmptyDays) { SwitchLabel(R.string.empty_days) }
            if (viewModel.taskApp() != null) TasksSwitch(viewModel, settings.showTasks)
            if (Build.VERSION.SDK_INT >= 36) AssistantSwitch(viewModel, settings.assistantAccess)
            val context = LocalContext.current
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
            Note(stringResource(R.string.info_text, version))
            TextButton({ context.open(PRIVACY_URL) }, Modifier.padding(horizontal = 4.dp)) {
                Text(stringResource(R.string.privacy_policy), color = colors.action, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun RowScope.SwitchLabel(text: Int) {
    Text(
        stringResource(text), Modifier.weight(1f).padding(end = 16.dp), color = LocalClearColors.current.heading,
        fontSize = 16.sp, lineHeight = 21.sp,
    )
}

/** The system learns it at once, so that assistants see the functions only while this is on. */
@RequiresApi(36)
@Composable
private fun AssistantSwitch(viewModel: CalendarViewModel, allowed: Boolean) {
    val context = LocalContext.current
    val possible by produceState(false) { value = canOfferToAssistants(context) }
    if (!possible) return
    LaunchedEffect(allowed) { offerToAssistants(context, allowed) }
    SwitchRow(allowed, viewModel::setAssistantAccess) { SwitchLabel(R.string.assistants) }
    Note(stringResource(R.string.assistants_note))
}

/** Turning it on asks for the permission of the task app first. */
@Composable
private fun TasksSwitch(viewModel: CalendarViewModel, chosen: Boolean) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (viewModel.tasksAllowed()) viewModel.setShowTasks(true) else context.toast(R.string.tasks_denied)
    }
    SwitchRow(chosen && viewModel.tasksAllowed(), { on ->
        if (on && !viewModel.tasksAllowed()) ask.launch(viewModel.taskPermissions()) else viewModel.setShowTasks(on)
    }) { SwitchLabel(R.string.show_tasks) }
}

/** The dot of the calendar. Its color changes in clearcal only. */
@Composable
private fun ColorButton(calendar: PhoneCalendar, isOwn: Boolean, onChoose: (Int?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.color_of, calendar.name)
    Box(Modifier.width(36.dp)) {
        // The dot stays in line with the other texts, the touch target reaches into the margin.
        Box(
            Modifier.offset((-8).dp).requiredSize(48.dp).clip(CircleShape).clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = label },
            Alignment.Center,
        ) { CalendarDot(calendar.color) }
    }
    if (!open) return
    fun choose(color: Int?) {
        open = false
        onChoose(color)
    }
    AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = {},
        dismissButton = { TextButton({ open = false }) { Text(stringResource(R.string.cancel), fontSize = 16.sp) } },
        title = { Text(calendar.name, fontSize = 20.sp, lineHeight = 26.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ColorChoice(PALETTE, calendar.color.takeIf { isOwn }) { choose(it) }
                if (isOwn) TextButton({ choose(null) }) { Text(stringResource(R.string.color_of_phone), fontSize = 16.sp) }
            }
        },
    )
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
