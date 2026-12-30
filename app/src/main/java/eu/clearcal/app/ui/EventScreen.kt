package eu.clearcal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.days
import eu.clearcal.app.core.deleteScopes
import eu.clearcal.app.core.parseSimpleRule
import eu.clearcal.app.ui.theme.LocalClearColors
import kotlinx.coroutines.flow.map

private class LoadedEvent(val details: EventDetails?)

/** Everything about one occurrence. Closes itself when the occurrence is gone. */
@Composable
fun EventScreen(viewModel: CalendarViewModel, page: Screen.Event, onBack: () -> Unit, onDeleted: (EventDetails) -> Unit, onEdit: (EventDetails) -> Unit) {
    val context = LocalContext.current
    val loaded by remember(page) { viewModel.event(page.eventId, page.occurrenceBegin).map(::LoadedEvent) }
        .collectAsStateWithLifecycle(null)
    Column(Modifier.fillMaxSize().background(LocalClearColors.current.page).safeDrawingPadding()) {
        PageBar("", onBack) {
            val details = loaded?.details
            if (details?.writable == true) {
                IconButton(onClick = { onEdit(details) }) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit), tint = LocalClearColors.current.heading)
                }
                DeleteButton(details) {
                    viewModel.delete(details, it)
                    onDeleted(details)
                }
            }
        }
        val event = loaded ?: return@Column
        if (event.details == null) {
            LaunchedEffect(Unit) {
                context.toast(R.string.event_gone)
                onBack()
            }
        } else {
            Details(viewModel, event.details)
        }
    }
}

@Composable
private fun DeleteButton(details: EventDetails, onDelete: (SeriesScope) -> Unit) {
    var asks by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { if (details.isSeries) asks = true else onDelete(SeriesScope.ALL) }) {
        Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete), tint = LocalClearColors.current.heading)
    }
    if (asks) {
        SeriesDialog(stringResource(R.string.delete), deleteScopes(details), emptyMap(), onDismiss = { asks = false }) {
            asks = false
            onDelete(it)
        }
    }
}

@Composable
private fun Details(viewModel: CalendarViewModel, details: EventDetails) {
    val colors = LocalClearColors.current
    val context = LocalContext.current
    val now by viewModel.now.collectAsStateWithLifecycle()
    val calendars by viewModel.calendars.collectAsStateWithLifecycle()
    val draft = details.draft
    val calendar = calendars.find { it.id == draft.calendarId }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), Arrangement.spacedBy(4.dp),
    ) {
        SelectionContainer {
            Text(
                draft.title.ifBlank { stringResource(R.string.no_title) },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).semantics { heading() },
                color = colors.heading, fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            spanText(draft.span, now.zone), Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = colors.heading,
            fontSize = 16.sp, lineHeight = 24.sp,
        )
        draft.rule?.let { rule ->
            val simple = remember(rule) { parseSimpleRule(rule, draft.span.days(draft.zone).start, draft.zone) }
            Detail(R.string.repetition, simple?.let { ruleText(it) } ?: (stringResource(R.string.repeat_special) + "\n" + rule))
        }
        if (draft.location.isNotBlank()) {
            Detail(R.string.location, draft.location.trim(), Modifier.clickable(role = Role.Button) { context.open(placeUrl(draft.location)) }, true)
        }
        if (draft.description.isNotBlank()) {
            val text = remember(draft.description) { linkedText(draft.description) }
            Detail(R.string.description) {
                SelectionContainer {
                    Text(
                        withLinks(text, SpanStyle(colors.action, textDecoration = TextDecoration.Underline)) { context.open(it) },
                        color = colors.heading, fontSize = 16.sp, lineHeight = 23.sp,
                    )
                }
            }
        }
        if (calendar != null) {
            Detail(R.string.calendar) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(14.dp).background(Color(draft.color ?: calendar.color), CircleShape))
                    Text(calendar.name, color = colors.heading, fontSize = 16.sp, lineHeight = 23.sp)
                }
            }
        }
        if (draft.reminders.isNotEmpty()) {
            val texts = draft.reminders.map { reminderText(it, draft.span is Span.AllDay) }
            Detail(R.string.reminders, texts.joinToString("\n"))
        }
    }
}

@Composable
private fun Detail(label: Int, text: String, modifier: Modifier = Modifier, isLink: Boolean = false) {
    val colors = LocalClearColors.current
    Detail(label, modifier) {
        Text(
            text, color = if (isLink) colors.action else colors.heading, fontSize = 16.sp, lineHeight = 23.sp,
            textDecoration = if (isLink) TextDecoration.Underline else null,
        )
    }
}

@Composable
private fun Detail(label: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            stringResource(label), color = LocalClearColors.current.body, fontSize = 14.sp, lineHeight = 19.sp,
        )
        content()
    }
}

private fun withLinks(text: LinkedText, style: SpanStyle, onOpen: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    append(text.text)
    for (link in text.links) {
        addLink(LinkAnnotation.Clickable(link.url, TextLinkStyles(style)) { onOpen(link.url) }, link.start, link.end)
    }
}
