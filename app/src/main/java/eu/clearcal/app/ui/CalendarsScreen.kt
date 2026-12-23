package eu.clearcal.app.ui

import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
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
                    SwitchRow(viewModel.isShown(calendar, settings), { viewModel.setCalendarShown(calendar.id, it) }) {
                        Box(Modifier.size(16.dp).background(Color(calendar.color), CircleShape))
                        Text(
                            calendar.name, Modifier.weight(1f).padding(horizontal = 16.dp), color = colors.heading,
                            fontSize = 16.sp, lineHeight = 21.sp,
                        )
                    }
                }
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
    val colors = LocalClearColors.current
    val formats = LocalFormats.current
    val region = stringResource(R.string.week_start_region, formats.weekday(weekRule(null, formats.region).firstDay))
    var open by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.DropdownList) { open = true }
                .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(stringResource(R.string.week_starts_on), color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp)
            Text(chosen?.let(formats::weekday) ?: region, color = colors.body, fontSize = 14.sp, lineHeight = 19.sp)
        }
        DropdownMenu(open, onDismissRequest = { open = false }, offset = DpOffset(16.dp, 0.dp)) {
            for (day in listOf(null, DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) {
                DropdownMenuItem(
                    text = { Text(day?.let(formats::weekday) ?: region, fontSize = 16.sp) },
                    onClick = {
                        open = false
                        onChoose(day)
                    },
                )
            }
        }
    }
}
