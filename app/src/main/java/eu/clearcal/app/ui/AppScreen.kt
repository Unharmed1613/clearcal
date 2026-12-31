package eu.clearcal.app.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.data.ViewKind
import eu.clearcal.app.ui.theme.LocalClearColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun AppScreen(
    viewModel: CalendarViewModel, agenda: LazyListState, onOpenCalendars: () -> Unit, onOpenInfo: () -> Unit,
    onOpen: (Occurrence) -> Unit, onAdd: (LocalDate) -> Unit,
) {
    KeepCurrent(viewModel)
    val colors = LocalClearColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selected by viewModel.selectedDay.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().background(colors.page)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        val view = settings?.lastView ?: return@Column
        val agendaDay by remember { derivedStateOf { agenda.firstVisibleDay() } }
        TopBar(
            title = LocalFormats.current.month(if (view == ViewKind.AGENDA) agendaDay ?: now.today else selected),
            onToday = {
                viewModel.goToToday()
                scope.launch { agenda.scrollToItem(0) }
            },
            onOpenCalendars = onOpenCalendars,
            onOpenInfo = onOpenInfo,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (view) {
                ViewKind.MONTH -> MonthView(viewModel, onOpen)
                ViewKind.WEEK -> TimeGridView(viewModel, dayCount = 7, onOpen)
                ViewKind.DAY -> TimeGridView(viewModel, dayCount = 1, onOpen)
                ViewKind.AGENDA -> AgendaView(viewModel, agenda, onOpen)
            }
            Column(Modifier.align(Alignment.BottomEnd), horizontalAlignment = Alignment.End) {
                UndoBar(viewModel)
                AddButton { onAdd(if (view == ViewKind.AGENDA) now.today else selected) }
            }
        }
        BottomBar(view, onShow = viewModel::show)
    }
}

/** Keeps "today" and the current time right: on return, at every full minute and after a change of time or zone. */
@Composable
private fun KeepCurrent(viewModel: CalendarViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refresh()
                delay(60_000 - System.currentTimeMillis() % 60_000)
            }
        }
    }
    val context = LocalContext.current
    DisposableEffect(viewModel, context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = viewModel.refresh()
        }
        val filter = IntentFilter(Intent.ACTION_TIMEZONE_CHANGED).apply { addAction(Intent.ACTION_TIME_CHANGED) }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
}

@Composable
private fun TopBar(title: String, onToday: () -> Unit, onOpenCalendars: () -> Unit, onOpenInfo: () -> Unit) {
    val colors = LocalClearColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, Modifier.weight(1f).semantics { heading() }, color = colors.heading,
            fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = onToday) { Text(stringResource(R.string.today), color = colors.action, fontSize = 16.sp) }
        Box {
            var open by remember { mutableStateOf(false) }
            IconButton(onClick = { open = true }) {
                Icon(painterResource(R.drawable.ic_more), stringResource(R.string.menu), tint = colors.heading)
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.calendars), fontSize = 16.sp) },
                    onClick = {
                        open = false
                        onOpenCalendars()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.info_page_title), fontSize = 16.sp) },
                    onClick = {
                        open = false
                        onOpenInfo()
                    },
                )
            }
        }
    }
}

/** For a few seconds after an event was deleted. */
@Composable
private fun UndoBar(viewModel: CalendarViewModel) {
    val colors = MaterialTheme.colorScheme
    val undoable by viewModel.undoable.collectAsStateWithLifecycle()
    val failed by viewModel.deleteFailed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(failed) {
        if (!failed) return@LaunchedEffect
        context.toast(R.string.delete_failed)
        viewModel.deleteFailureSeen()
    }
    if (undoable == null) return
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().background(colors.inverseSurface, RoundedCornerShape(12.dp)).heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.event_deleted), Modifier.weight(1f), color = colors.inverseOnSurface, fontSize = 16.sp, lineHeight = 21.sp)
        TextButton(viewModel::undoDelete) {
            Text(stringResource(R.string.undo), color = colors.inversePrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** What the lists leave free at the end, so that the button covers nothing. */
val AddButtonSpace = 88.dp

@Composable
private fun AddButton(onClick: () -> Unit) {
    val colors = LocalClearColors.current
    FloatingActionButton(onClick, Modifier.padding(16.dp), RoundedCornerShape(16.dp), colors.action, colors.onAction) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.new_event))
    }
}

private val ViewKind.label: Int
    get() = when (this) {
        ViewKind.MONTH -> R.string.view_month
        ViewKind.WEEK -> R.string.view_week
        ViewKind.DAY -> R.string.view_day
        ViewKind.AGENDA -> R.string.view_agenda
    }

private val ViewKind.icon: Int
    get() = when (this) {
        ViewKind.MONTH -> R.drawable.ic_month
        ViewKind.WEEK -> R.drawable.ic_week
        ViewKind.DAY -> R.drawable.ic_day
        ViewKind.AGENDA -> R.drawable.ic_agenda
    }

@Composable
private fun BottomBar(current: ViewKind, onShow: (ViewKind) -> Unit) {
    val colors = LocalClearColors.current
    Row(
        Modifier.fillMaxWidth().background(colors.bar)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .padding(horizontal = 4.dp, vertical = 4.dp).selectableGroup(),
    ) {
        for (view in ViewKind.entries) {
            val selected = view == current
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (selected) colors.tint else colors.bar)
                    .selectable(selected, role = Role.Tab) { onShow(view) }
                    .heightIn(min = 48.dp).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val color = if (selected) colors.heading else colors.body
                Icon(painterResource(view.icon), null, Modifier.size(22.dp), tint = color)
                Text(
                    stringResource(view.label), color = color, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

/** The keys of the agenda start with the day, see [AgendaView]. */
private fun LazyListState.firstVisibleDay(): LocalDate? =
    (layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String)?.take(10)?.let(LocalDate::parse)
