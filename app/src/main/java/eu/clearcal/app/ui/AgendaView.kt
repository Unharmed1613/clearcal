package eu.clearcal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.AGENDA_YEARS
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.core.AgendaDay
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.data.openTaskIntent
import eu.clearcal.app.ui.theme.LocalClearColors
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private const val LOAD_AHEAD = 10

private class Loaded(val end: LocalDate, val days: List<AgendaDay>)

/** All occurrences from today on. Every key starts with the day, so that the title can follow. */
@Composable
fun AgendaView(viewModel: CalendarViewModel, state: LazyListState, onOpen: (Occurrence) -> Unit) {
    val colors = LocalClearColors.current
    val now by viewModel.now.collectAsStateWithLifecycle()
    val end by viewModel.agendaEnd.collectAsStateWithLifecycle()
    val today = now.today
    val current by remember(today, end) { viewModel.agenda(today, end).map { Loaded(end, it) } }.collectAsStateWithLifecycle(null)
    val loaded = current ?: return

    // A long gap without events is loaded step by step until something comes or the end is reached.
    val nearEnd by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - LOAD_AHEAD
        }
    }
    LaunchedEffect(loaded, nearEnd, end) {
        if (nearEnd && loaded.end == end) viewModel.extendAgenda()
    }

    val context = LocalContext.current
    val failed by viewModel.checkOffFailed.collectAsStateWithLifecycle()
    LaunchedEffect(failed) {
        if (!failed) return@LaunchedEffect
        context.toast(R.string.check_off_failed)
        viewModel.checkOffFailureSeen()
    }

    if (loaded.days.isEmpty()) {
        if (loaded.end >= today.plusYears(AGENDA_YEARS)) {
            Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
                Text(stringResource(R.string.no_upcoming), color = colors.body, fontSize = 16.sp, textAlign = TextAlign.Center)
            }
        }
        return
    }
    val target by viewModel.target.collectAsStateWithLifecycle()
    LaunchedEffect(loaded, target) {
        val day = target ?: return@LaunchedEffect
        if (loaded.days.any { it.day == day }) state.scrollToItem(loaded.days.takeWhile { it.day < day }.sumOf { it.items })
        // Not loaded yet, or the change did not arrive yet.
        else if (day > loaded.end && loaded.end < today.plusYears(AGENDA_YEARS)) return@LaunchedEffect viewModel.extendAgenda()
        else if (day >= today && day <= loaded.end) return@LaunchedEffect
        viewModel.targetReached()
    }
    LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(bottom = AddButtonSpace)) {
        for (entry in loaded.days) {
            val day = entry.day
            stickyHeader(key = "$day") {
                Text(
                    when (day) {
                        today -> stringResource(R.string.today)
                        today.plusDays(1) -> stringResource(R.string.tomorrow)
                        else -> LocalFormats.current.date(day, today)
                    },
                    Modifier.fillMaxWidth().background(colors.page).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
                        .semantics { heading() },
                    color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            if (entry.tasks.isEmpty() && entry.occurrences.isEmpty()) {
                item(key = "$day/empty") {
                    Text(
                        stringResource(R.string.no_events), Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                        color = colors.body, fontSize = 14.sp, lineHeight = 19.sp,
                    )
                }
            }
            items(entry.tasks, key = { "$day/task/${it.id}" }) { task ->
                TaskRow(task, today, viewModel::complete) {
                    viewModel.taskApp()?.let { context.startOrToast(openTaskIntent(it, task)) }
                }
            }
            itemsIndexed(entry.occurrences, key = { index, _ -> "$day/$index" }) { _, occurrence ->
                OccurrenceRow(occurrence, day, now.zone, onOpen)
            }
        }
    }
}
