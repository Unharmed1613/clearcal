package eu.clearcal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.Now
import eu.clearcal.app.R
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.Pages
import eu.clearcal.app.core.WeekRule
import eu.clearcal.app.core.calendarDots
import eu.clearcal.app.core.monthGrid
import eu.clearcal.app.core.weekNumber
import eu.clearcal.app.core.weekRule
import eu.clearcal.app.data.Settings
import eu.clearcal.app.ui.theme.LocalClearColors
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun rememberWeekRule(settings: Settings): WeekRule {
    val region = LocalFormats.current.region
    return remember(settings.weekStart, region) { weekRule(settings.weekStart, region) }
}

/** The month with a dot per calendar, and the occurrences of the selected day. */
@Composable
fun MonthView(viewModel: CalendarViewModel, onOpen: (Occurrence) -> Unit) {
    val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return
    val selected by viewModel.selectedDay.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    val jump by viewModel.jumps.collectAsStateWithLifecycle()
    val rule = rememberWeekRule(settings)
    val pager = rememberFollowingPager(Pages.monthPage(YearMonth.from(selected)), Pages.monthCount, jump) {
        val month = Pages.month(it)
        viewModel.select(if (month == YearMonth.from(now.today)) now.today else month.atDay(1))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Month(viewModel, pager, rule, settings.showWeekNumbers, selected, now.today)
                }
                DayList(viewModel, selected, now, onOpen, Modifier.weight(1f))
            }
        } else {
            Column {
                Month(viewModel, pager, rule, settings.showWeekNumbers, selected, now.today)
                HorizontalDivider(Modifier.padding(top = 4.dp), color = LocalClearColors.current.tint)
                DayList(viewModel, selected, now, onOpen, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Month(
    viewModel: CalendarViewModel, pager: PagerState, rule: WeekRule, weekNumbers: Boolean, selected: LocalDate, today: LocalDate,
) {
    val colors = LocalClearColors.current
    val formats = LocalFormats.current
    val gutter = if (weekNumbers) with(LocalDensity.current) { 22.sp.toDp() } else 0.dp
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).clearAndSetSemantics {}) {
        Box(Modifier.width(gutter))
        repeat(7) {
            Text(
                formats.shortWeekday(rule.firstDay.plus(it.toLong())), Modifier.weight(1f), color = colors.body,
                autoSize = shrinkFrom(13.sp), textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
            )
        }
    }
    HorizontalPager(pager, Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { page ->
        val month = Pages.month(page)
        val grid = remember(month, rule) { rule.monthGrid(month) }
        val days by remember(grid) { viewModel.days(grid.first(), grid.last()) }.collectAsStateWithLifecycle(emptyMap())
        Column(Modifier.padding(horizontal = 8.dp)) {
            for (week in grid.chunked(7)) {
                Row {
                    if (weekNumbers) {
                        val number = rule.weekNumber(week.first())
                        val spoken = stringResource(R.string.week_number, number)
                        // As high as the circle of a day, so that both numbers are on one line.
                        Box(Modifier.width(gutter).padding(top = 2.dp).height(daySize()), Alignment.CenterStart) {
                            Text(
                                formats.number(number), Modifier.semantics { contentDescription = spoken },
                                color = colors.body, fontSize = 11.sp, maxLines = 1,
                            )
                        }
                    }
                    for (day in week) {
                        DayCell(
                            day, days[day].orEmpty(), Modifier.weight(1f), inMonth = YearMonth.from(day) == month,
                            isToday = day == today, isSelected = day == selected, onClick = { viewModel.select(day) },
                        )
                    }
                }
            }
        }
    }
}

/** Grows with the font size. */
@Composable
private fun daySize(): Dp = with(LocalDensity.current) { 22.sp.toDp() } + 12.dp

@Composable
private fun DayCell(
    day: LocalDate, occurrences: List<Occurrence>, modifier: Modifier, inMonth: Boolean, isToday: Boolean, isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalClearColors.current
    val count = if (occurrences.isEmpty()) stringResource(R.string.no_events)
    else pluralStringResource(R.plurals.event_count, occurrences.size, occurrences.size)
    val spoken = listOfNotNull(
        LocalFormats.current.date(day), if (isToday) stringResource(R.string.today) else null, count,
    ).joinToString(", ")
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                selected = isSelected
            }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(daySize())
                .then(if (isSelected) Modifier.border(2.dp, colors.action, CircleShape) else Modifier)
                .then(if (isToday) Modifier.padding(4.dp).background(colors.action, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                LocalFormats.current.number(day.dayOfMonth), fontSize = 16.sp, maxLines = 1, softWrap = false,
                fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isToday -> colors.onAction
                    inMonth -> colors.heading
                    // As pale as 4.5:1 allows.
                    else -> colors.body.copy(alpha = if (colors.page.luminance() > 0.5f) 0.85f else 0.55f)
                },
            )
        }
        Row(Modifier.padding(vertical = 2.dp).height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (color in calendarDots(occurrences)) {
                Box(Modifier.size(6.dp).background(Color(color).copy(alpha = if (inMonth) 1f else 0.55f), CircleShape))
            }
        }
    }
}

@Composable
private fun DayList(viewModel: CalendarViewModel, day: LocalDate, now: Now, onOpen: (Occurrence) -> Unit, modifier: Modifier) {
    val colors = LocalClearColors.current
    val loaded by remember(day) { viewModel.days(day, day).map { day to it[day].orEmpty() } }
        .collectAsStateWithLifecycle(null)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = AddButtonSpace)) {
        item {
            Text(
                LocalFormats.current.date(day, now.today),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp).semantics { heading() },
                color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        // Until the day is loaded the list stays empty, so that "No events" does not flash up.
        val occurrences = loaded?.takeIf { it.first == day }?.second ?: return@LazyColumn
        if (occurrences.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.no_events), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = colors.body, fontSize = 16.sp,
                )
            }
        }
        items(occurrences) { OccurrenceRow(it, day, now.zone, onOpen) }
    }
}
