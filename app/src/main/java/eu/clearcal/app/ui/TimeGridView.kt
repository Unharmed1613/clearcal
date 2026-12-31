package eu.clearcal.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.Now
import eu.clearcal.app.R
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.Pages
import eu.clearcal.app.core.Placed
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.layoutDay
import eu.clearcal.app.core.startOfWeek
import eu.clearcal.app.core.textOn
import eu.clearcal.app.core.timeOn
import eu.clearcal.app.core.weekNumber
import eu.clearcal.app.data.ViewKind
import eu.clearcal.app.ui.theme.LocalClearColors
import kotlinx.coroutines.flow.drop
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private val HourHeight = 56.dp
private const val ALL_DAY_ROWS = 3

private fun minutesToDp(minutes: Int): Dp = HourHeight * (minutes / 60f)

/** A week ([dayCount] 7) or a single day (1) as a grid of hours. */
@Composable
fun TimeGridView(viewModel: CalendarViewModel, dayCount: Int, onOpen: (Occurrence) -> Unit) {
    val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return
    val selected by viewModel.selectedDay.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    val rule = rememberWeekRule(settings)
    val jump by viewModel.jumps.collectAsStateWithLifecycle()
    val isWeek = dayCount > 1
    val pager = rememberFollowingPager(
        page = if (isWeek) Pages.weekPage(selected, rule) else Pages.dayPage(selected),
        pageCount = if (isWeek) Pages.weekCount else Pages.dayCount,
        jump = jump,
    ) {
        val weekday = ChronoUnit.DAYS.between(rule.startOfWeek(selected), selected)
        viewModel.select(if (isWeek) Pages.weekStart(it, rule).plusDays(weekday) else Pages.day(it))
    }
    var allDayOpen by remember { mutableStateOf(false) }
    val gutter = gutterWidth(isWeek && settings.showWeekNumbers)

    BoxWithConstraints {
        val allDayHeight = maxHeight * 0.4f
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
            val first = if (isWeek) Pages.weekStart(page, rule) else Pages.day(page)
            val days = remember(first, dayCount) { List(dayCount) { first.plusDays(it.toLong()) } }
            val occurrences by remember(days) { viewModel.days(days.first(), days.last()) }.collectAsStateWithLifecycle(emptyMap())
            Column {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(gutter), Alignment.Center) {
                        if (isWeek && settings.showWeekNumbers) WeekNumber(rule.weekNumber(first))
                    }
                    for (day in days) {
                        DayHeader(day, day == now.today, isWeek, Modifier.weight(1f)) {
                            viewModel.select(day)
                            viewModel.show(ViewKind.DAY)
                        }
                    }
                }
                AllDayRows(days, occurrences, gutter, allDayHeight, allDayOpen, onToggle = { allDayOpen = !allDayOpen }, onOpen)
                HorizontalDivider(color = LocalClearColors.current.tint)
                Hours(days, occurrences, now, gutter, viewModel, leads = page == pager.settledPage, onOpen)
            }
        }
    }
}

/** Wide enough for every hour, whatever the clock and the font size. */
@Composable
private fun gutterWidth(weekNumbers: Boolean): Dp {
    val formats = LocalFormats.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.merge(TextStyle(fontSize = 11.sp))
    val week = if (weekNumbers) stringResource(R.string.week_short, 53) else ""
    return remember(formats, density, week, style) {
        val widest = (List(24, formats::hour) + week).maxOf { measurer.measure(it, style).size.width }
        with(density) { widest.toDp() } + 10.dp
    }
}

@Composable
private fun WeekNumber(number: Int) {
    val spoken = stringResource(R.string.week_number, number)
    Text(
        stringResource(R.string.week_short, number), Modifier.clearAndSetSemantics { contentDescription = spoken },
        color = LocalClearColors.current.body, fontSize = 11.sp, maxLines = 1,
    )
}

@Composable
private fun DayHeader(day: LocalDate, isToday: Boolean, isWeek: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val colors = LocalClearColors.current
    val formats = LocalFormats.current
    val spoken = listOfNotNull(formats.date(day), if (isToday) stringResource(R.string.today) else null).joinToString(", ")
    val openable = if (isWeek) {
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = stringResource(R.string.open_day), onClick = onOpen)
    } else {
        Modifier
    }
    Column(
        modifier.then(openable).clearAndSetSemantics {
            contentDescription = spoken
            heading()
        }.heightIn(min = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (isWeek) formats.shortWeekday(day.dayOfWeek) else formats.weekday(day.dayOfWeek),
            color = colors.body, autoSize = shrinkFrom(13.sp), lineHeight = 17.sp, maxLines = 1, softWrap = false,
        )
        Box(
            Modifier.size(with(LocalDensity.current) { 20.sp.toDp() } + 10.dp)
                .then(if (isToday) Modifier.background(colors.action, CircleShape) else Modifier),
            Alignment.Center,
        ) {
            Text(
                formats.number(day.dayOfMonth), color = if (isToday) colors.onAction else colors.heading, fontSize = 16.sp,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false,
            )
        }
    }
}

/** The all-day occurrences of each day, three at most until opened. */
@Composable
private fun AllDayRows(
    days: List<LocalDate>, occurrences: Map<LocalDate, List<Occurrence>>, gutter: Dp, maxHeight: Dp, open: Boolean,
    onToggle: () -> Unit, onOpen: (Occurrence) -> Unit,
) {
    val colors = LocalClearColors.current
    val allDay = days.map { day -> occurrences[day].orEmpty().filter { it.span is Span.AllDay } }
    if (allDay.all { it.isEmpty() }) return
    Row(Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(rememberScrollState()).padding(start = gutter, bottom = 4.dp)) {
        allDay.forEachIndexed { index, all ->
            Column(Modifier.weight(1f).padding(horizontal = 1.dp), Arrangement.spacedBy(2.dp)) {
                for (occurrence in if (open) all else all.take(ALL_DAY_ROWS)) {
                    val spoken = spokenText(occurrence, days[index], stringResource(R.string.all_day))
                    Text(
                        titleOf(occurrence),
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color(occurrence.color))
                            .opens(spoken) { onOpen(occurrence) }.padding(horizontal = 4.dp, vertical = 2.dp),
                        color = Color(textOn(occurrence.color)), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1,
                        overflow = if (days.size > 1) TextOverflow.Clip else TextOverflow.Ellipsis, softWrap = days.size == 1,
                    )
                }
                if (all.size > ALL_DAY_ROWS) {
                    val spoken = stringResource(if (open) R.string.show_less else R.string.show_all)
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 32.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onToggle)
                            .clearAndSetSemantics { contentDescription = spoken },
                        Alignment.Center,
                    ) {
                        Text(
                            if (open) "−" else stringResource(R.string.more_all_day, all.size - ALL_DAY_ROWS),
                            color = colors.action, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Hours(
    days: List<LocalDate>, occurrences: Map<LocalDate, List<Occurrence>>, now: Now, gutter: Dp,
    viewModel: CalendarViewModel, leads: Boolean, onOpen: (Occurrence) -> Unit,
) {
    val colors = LocalClearColors.current
    val formats = LocalFormats.current
    // All pages scroll as one: the settled page leads, the others follow. "Today" moves them all.
    val hour = with(LocalDensity.current) { HourHeight.toPx() }
    fun pixels(minute: Int) = (minute * hour / 60).roundToInt()
    fun minute(pixels: Int) = (pixels * 60 / hour).roundToInt()
    val scroll = remember { ScrollState(pixels(viewModel.gridMinute.value)) }
    LaunchedEffect(scroll, hour, leads) {
        if (leads) snapshotFlow { scroll.value }.drop(1).collect { viewModel.scrollGrid(minute(it)) }
    }
    LaunchedEffect(scroll, hour, leads) {
        viewModel.gridMinute.collect {
            if (minute(scroll.value) != it) {
                if (leads && !scroll.isScrollInProgress) scroll.animateScrollTo(pixels(it)) else if (!leads) scroll.scrollTo(pixels(it))
            }
        }
    }
    Row(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = AddButtonSpace).height(HourHeight * 24)) {
        Box(Modifier.width(gutter).fillMaxHeight().clearAndSetSemantics {}) {
            val lineHeight = 14.sp
            val half = with(LocalDensity.current) { lineHeight.toDp() } / 2
            for (hour in 1..23) {
                Text(
                    formats.hour(hour), Modifier.fillMaxWidth().offset(y = HourHeight * hour - half).padding(end = 5.dp),
                    color = colors.body, fontSize = 11.sp, lineHeight = lineHeight, textAlign = TextAlign.End, maxLines = 1,
                )
            }
        }
        Row(
            Modifier.weight(1f).fillMaxHeight().drawBehind {
                for (hour in 1..23) {
                    val y = HourHeight.toPx() * hour
                    drawLine(colors.soft, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
            },
        ) {
            for (day in days) {
                if (days.size > 1) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.soft))
                DayColumn(day, occurrences[day].orEmpty(), now, isWeek = days.size > 1, onOpen, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayColumn(
    day: LocalDate, occurrences: List<Occurrence>, now: Now, isWeek: Boolean, onOpen: (Occurrence) -> Unit, modifier: Modifier,
) {
    val placed = remember(day, occurrences, now.zone) { layoutDay(occurrences, day, now.zone) }
    BoxWithConstraints(modifier.fillMaxHeight()) {
        for (place in placed) {
            val width = maxWidth / place.columns
            Block(
                place, day, now, isWeek, onOpen,
                Modifier.offset(x = width * place.column, y = minutesToDp(place.startMinute))
                    .size(width, minutesToDp(place.endMinute - place.startMinute)),
            )
        }
        if (day == now.today) {
            Box(Modifier.offset(y = minutesToDp(now.minute) - 1.dp).fillMaxWidth().height(2.dp).background(LocalClearColors.current.error))
        }
    }
}

@Composable
private fun Block(place: Placed, day: LocalDate, now: Now, isWeek: Boolean, onOpen: (Occurrence) -> Unit, modifier: Modifier) {
    val occurrence = place.occurrence
    val time = timeText(occurrence.span.timeOn(day, now.zone))
    val spoken = spokenText(occurrence, day, time)
    val text = Color(textOn(occurrence.color))
    val lineHeight = 16.sp
    Column(
        modifier.padding(end = 1.dp, bottom = 1.dp).clip(RoundedCornerShape(5.dp)).background(Color(occurrence.color))
            .opens(spoken) { onOpen(occurrence) }.padding(horizontal = if (isWeek) 2.dp else 6.dp, vertical = 2.dp),
    ) {
        val room = minutesToDp(place.endMinute - place.startMinute) - 5.dp
        val fitting = with(LocalDensity.current) { (room / lineHeight.toDp()).toInt() }
        val lines = fitting.coerceAtLeast(1)
        val fontSize = if (isWeek) 11.sp else 13.sp
        Text(
            titleOf(occurrence), color = text, fontSize = fontSize,
            // A short event with a large font: smaller text instead of half a line.
            autoSize = if (fitting == 0) shrinkFrom(fontSize) else null,
            lineHeight = if (fitting == 0) TextUnit.Unspecified else lineHeight,
            fontWeight = FontWeight.Medium, maxLines = if (isWeek) lines else minOf(lines, 2),
            overflow = if (isWeek) TextOverflow.Clip else TextOverflow.Ellipsis,
        )
        if (!isWeek && lines > 1) {
            Text(
                listOf(time, occurrence.location).filter { it.isNotBlank() }.joinToString(" · "),
                color = text, fontSize = 12.sp, lineHeight = lineHeight, maxLines = lines - 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Tapping opens the event. Only [spoken] is read out, so the action has to be named with it. */
private fun Modifier.opens(spoken: String, onOpen: () -> Unit) = clickable(onClick = onOpen).clearAndSetSemantics {
    contentDescription = spoken
    role = Role.Button
    onClick {
        onOpen()
        true
    }
}

@Composable
private fun spokenText(occurrence: Occurrence, day: LocalDate, time: String): String =
    listOf(titleOf(occurrence), time, LocalFormats.current.date(day), occurrence.location)
        .filter { it.isNotBlank() }.joinToString(", ")
