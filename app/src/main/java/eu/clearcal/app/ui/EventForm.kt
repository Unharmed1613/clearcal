package eu.clearcal.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.Now
import eu.clearcal.app.R
import eu.clearcal.app.core.FormState
import eu.clearcal.app.core.Frequency
import eu.clearcal.app.core.Mark
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.QuickLanguage
import eu.clearcal.app.core.RepeatEnd
import eu.clearcal.app.core.SimpleRule
import eu.clearcal.app.core.TitleReading
import eu.clearcal.app.core.endsBeforeBegin
import eu.clearcal.app.core.isChanged
import eu.clearcal.app.core.repeatEndsBeforeBegin
import eu.clearcal.app.core.weekRule
import eu.clearcal.app.core.withAllDay
import eu.clearcal.app.core.withBegin
import eu.clearcal.app.core.withColor
import eu.clearcal.app.core.withDescription
import eu.clearcal.app.core.withEnd
import eu.clearcal.app.core.withLocation
import eu.clearcal.app.core.withReminders
import eu.clearcal.app.core.withRepeat
import eu.clearcal.app.data.PhoneCalendarSource
import eu.clearcal.app.data.PhoneEventStore
import eu.clearcal.app.data.settings
import eu.clearcal.app.data.shows
import eu.clearcal.app.ui.theme.LocalClearColors
import kotlinx.coroutines.flow.drop
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Creates or changes an event. [onSaved] gets the day of the event. */
@Composable
fun EventFormScreen(calendar: CalendarViewModel, page: Screen.Form, onClose: () -> Unit, onSaved: (LocalDate) -> Unit) {
    val app = LocalContext.current.applicationContext
    val viewModel = viewModel(key = page.id) {
        EventFormViewModel(page.start, PhoneEventStore(app), PhoneCalendarSource(app), app.settings(), createSavedStateHandle()) {
            Now(Instant.now(), ZoneId.systemDefault())
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val step by viewModel.step.collectAsStateWithLifecycle()
    val calendars by viewModel.calendars.collectAsStateWithLifecycle()
    val settings by calendar.settings.collectAsStateWithLifecycle()
    val reading = rememberReading(settings?.weekStart)
    var leaving by rememberSaveable { mutableStateOf(false) }
    fun close() {
        if (state?.isChanged == true) leaving = true else onClose()
    }
    BackHandler { close() }
    Column(Modifier.fillMaxSize().background(LocalClearColors.current.page).safeDrawingPadding()) {
        PageBar(
            stringResource(if (page.start is FormStart.Edit) R.string.edit_event else R.string.new_event), ::close,
            R.drawable.ic_close, R.string.close,
        ) {
            val form = state
            TextButton(onClick = { viewModel.save() }, enabled = form != null && !form.endsBeforeBegin && !form.repeatEndsBeforeBegin) {
                Text(stringResource(R.string.save), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        // Kept while the form is open, although showing the hint counts as seen.
        val showsGoogleHint = rememberHasGoogleCalendar() && settings?.let { rememberSaveable { !it.googleHintSeen } } == true
        state?.let {
            val isHidden = calendars.find { calendar -> calendar.id == it.calendarId }?.let { calendar -> settings?.shows(calendar) } == false
            Fields(it, calendars, reading, viewModel, page.start is FormStart.New, isHidden, showsGoogleHint, calendar::setGoogleHintSeen)
        }
    }
    if (leaving) {
        Question(
            stringResource(R.string.discard_changes), stringResource(R.string.discard), onClose, stringResource(R.string.keep_editing),
            onNo = { leaving = false },
        )
    }
    Questions(step, viewModel, onClose, onSaved)
}

@Composable
private fun Questions(step: FormStep, viewModel: EventFormViewModel, onClose: () -> Unit, onSaved: (LocalDate) -> Unit) {
    when (step) {
        FormStep.Editing -> {}
        is FormStep.AskScope -> SeriesDialog(
            stringResource(R.string.scope_title_save), step.scopes, step.resets, onDismiss = viewModel::dismiss, onChoose = { viewModel.save(it) },
        )
        FormStep.AskOverwrite -> Question(
            stringResource(R.string.changed_elsewhere), stringResource(R.string.keep_mine), { viewModel.save(overwrite = true) },
            stringResource(R.string.discard_mine), onNo = onClose, onDismiss = viewModel::dismiss,
        )
        FormStep.Gone -> Question(
            stringResource(R.string.deleted_elsewhere), stringResource(R.string.save_as_new), viewModel::saveAsNew,
            stringResource(R.string.discard_mine), onNo = onClose, onDismiss = viewModel::dismiss,
        )
        FormStep.OccurrenceGone -> Question(
            stringResource(R.string.occurrence_gone), stringResource(R.string.save_as_single), viewModel::saveAsNew,
            stringResource(R.string.discard_mine), onNo = onClose, onDismiss = viewModel::dismiss,
        )
        FormStep.Failed -> Question(
            stringResource(R.string.save_failed), stringResource(R.string.ok), viewModel::dismiss, onDismiss = viewModel::dismiss,
        )
        FormStep.NoCalendar -> Question(stringResource(R.string.no_writable_calendar), stringResource(R.string.ok), onClose, onDismiss = onClose)
        is FormStep.Done -> LaunchedEffect(step) { onSaved(step.day) }
    }
}

/** English is always read, and the language of the app. */
@Composable
private fun rememberReading(weekStart: DayOfWeek?): TitleReading {
    val formats = LocalFormats.current
    return remember(formats, weekStart) {
        val languages = if (formats.locale.language == "de") QuickLanguage.entries.toSet() else setOf(QuickLanguage.ENGLISH)
        TitleReading(weekRule(weekStart, formats.region).firstDay, languages)
    }
}

@Composable
private fun Fields(
    form: FormState, calendars: List<PhoneCalendar>, reading: TitleReading, viewModel: EventFormViewModel, isNew: Boolean,
    isHidden: Boolean, showsGoogleHint: Boolean, onGoogleHint: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Title(form, reading, viewModel, isNew)
        Times(form, viewModel::change)
        val current = calendars.find { it.id == form.calendarId }
        ChoiceRow(
            stringResource(R.string.calendar), current?.name.orEmpty(), calendars, { it.name }, viewModel::choose,
            enabled = viewModel.canChangeCalendar,
        ) { CalendarDot(it.color) }
        if (isHidden) Hint(R.string.calendar_hidden_here)
        if (viewModel.canRepeat) Repetition(form, viewModel::change)
        val access = rememberNotificationAccess()
        Reminders(form, current?.maxReminders ?: 1, viewModel::change, onAdd = access.request)
        if (form.reminders.isNotEmpty()) {
            if (!access.isAllowed) NotificationsOffHint()
            if (current?.visibleInSystem == false) Hint(R.string.calendar_hidden_on_phone)
            if (showsGoogleHint) {
                GoogleCalendarHint()
                LaunchedEffect(Unit) { onGoogleHint() }
            }
        }
        Section(stringResource(R.string.location))
        TextLine(form.location, stringResource(R.string.location), KeyboardCapitalization.Words) { viewModel.change { form -> form.withLocation(it) } }
        Section(stringResource(R.string.description))
        TextLine(form.description, stringResource(R.string.description), KeyboardCapitalization.Sentences, lines = 3) {
            viewModel.change { form -> form.withDescription(it) }
        }
        val eventColors by viewModel.colors.collectAsStateWithLifecycle()
        More(form, eventColors, viewModel::change)
    }
}

@Composable
private fun Title(form: FormState, reading: TitleReading, viewModel: EventFormViewModel, isNew: Boolean) {
    val colors = LocalClearColors.current
    val focus = remember { FocusRequester() }
    var wasFocused by rememberSaveable { mutableStateOf(!isNew || form.original != null) }
    LaunchedEffect(Unit) {
        if (!wasFocused) focus.requestFocus()
        wasFocused = true
    }
    TextLine(
        form.text, stringResource(R.string.title), KeyboardCapitalization.Sentences, Modifier.focusRequester(focus), size = 20.sp,
        example = if (isNew) stringResource(R.string.title_example) else stringResource(R.string.title), marks = form.marks,
    ) { viewModel.type(it.replace('\n', ' '), reading) }
    if (form.marks.isEmpty()) return
    FlowRow(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        for (mark in form.marks) {
            val phrase = form.text.substring(mark.range)
            val label = stringResource(R.string.keep_in_title, phrase)
            Box(
                Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = label) { viewModel.removeMark(mark, reading) }
                    .clearAndSetSemantics {
                        contentDescription = label
                        role = Role.Button
                        onClick { viewModel.removeMark(mark, reading); true }
                    },
                Alignment.Center,
            ) {
                Row(
                    Modifier.background(colors.soft, RoundedCornerShape(16.dp)).padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
                ) {
                    Text(phrase, color = colors.heading, fontSize = 14.sp, lineHeight = 19.sp)
                    Icon(painterResource(R.drawable.ic_close), null, Modifier.size(16.dp), tint = colors.heading)
                }
            }
        }
    }
}

/** [text] is only the beginning, afterwards the field keeps the text itself. */
@Composable
private fun TextLine(
    text: String, label: String, capitalization: KeyboardCapitalization, modifier: Modifier = Modifier, size: TextUnit = 16.sp, lines: Int = 1,
    example: String = "", marks: List<Mark> = emptyList(), onChange: (String) -> Unit,
) {
    val colors = LocalClearColors.current
    val state = rememberTextFieldState(text)
    val report by rememberUpdatedState(onChange)
    val marked by rememberUpdatedState(marks)
    // Always the same one: with a new one the field starts over and loses what is typed at that moment.
    val highlight = remember(colors) {
        OutputTransformation {
            for (mark in marked) if (mark.last < length) addStyle(SpanStyle(background = colors.tint), mark.first, mark.last + 1)
        }
    }
    LaunchedEffect(state) { snapshotFlow { state.text.toString() }.drop(1).collect { report(it) } }
    BasicTextField(
        state, modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).semantics { contentDescription = label },
        textStyle = TextStyle(colors.heading, size, lineHeight = size * 1.35f),
        cursorBrush = SolidColor(colors.action),
        keyboardOptions = KeyboardOptions(capitalization, imeAction = if (lines > 1) ImeAction.Default else ImeAction.Done),
        lineLimits = TextFieldLineLimits.MultiLine(lines),
        outputTransformation = highlight,
        decorator = { field ->
            Box(
                Modifier.background(colors.raised, RoundedCornerShape(12.dp)).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                Alignment.CenterStart,
            ) {
                if (state.text.isEmpty() && example.isNotEmpty()) {
                    Text(example, Modifier.clearAndSetSemantics {}, color = colors.body.copy(alpha = 0.7f), fontSize = size, lineHeight = size * 1.35f)
                }
                field()
            }
        },
    )
}

@Composable
private fun Times(form: FormState, change: ((FormState) -> FormState) -> Unit) {
    val colors = LocalClearColors.current
    SwitchRow(form.allDay, { change { form -> form.withAllDay(it) } }) {
        Text(stringResource(R.string.all_day), Modifier.weight(1f), color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp)
    }
    TimeLine(R.string.begin, form.firstDay, form.begin, form.allDay) { day, time -> change { it.withBegin(day, time) } }
    TimeLine(R.string.end, form.lastDay, form.end, form.allDay) { day, time -> change { it.withEnd(day, time) } }
    if (form.endsBeforeBegin) ErrorText(R.string.end_before_begin)
}

@Composable
private fun ErrorText(text: Int) {
    Text(
        stringResource(text), Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = LocalClearColors.current.error, fontSize = 14.sp, lineHeight = 19.sp,
    )
}

@Composable
private fun TimeLine(label: Int, day: LocalDate, time: LocalTime, allDay: Boolean, onChange: (LocalDate, LocalTime) -> Unit) {
    val formats = LocalFormats.current
    var picksDay by rememberSaveable { mutableStateOf(false) }
    var picksTime by rememberSaveable { mutableStateOf(false) }
    val name = stringResource(label)
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.padding(end = 12.dp), color = LocalClearColors.current.heading, fontSize = 16.sp, lineHeight = 21.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ValueButton(formats.mediumDate(day), "$name, ${formats.date(day)}") { picksDay = true }
            if (!allDay) ValueButton(formats.time(time), "$name, ${formats.time(time)}") { picksTime = true }
        }
    }
    if (picksDay) DayDialog(day, onDismiss = { picksDay = false }) { onChange(it, time) }
    if (picksTime) ClockDialog(name, time, onDismiss = { picksTime = false }) { onChange(day, it) }
}

@Composable
private fun ValueButton(text: String, description: String, onClick: () -> Unit) {
    val colors = LocalClearColors.current
    Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Text(
            text,
            Modifier.background(colors.raised, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
                .semantics { contentDescription = description },
            color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(day: LocalDate, onDismiss: () -> Unit, onChoose: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(
        day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = minOf(day.year, 1900)..maxOf(day.year, 2100),
    )
    DatePickerDialog(
        onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onChoose(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.ok), fontSize = 16.sp) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel), fontSize = 16.sp) } },
    ) { DatePicker(state, Modifier.verticalScroll(rememberScrollState())) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClockDialog(title: String, time: LocalTime, onDismiss: () -> Unit, onChoose: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(time.hour, time.minute, LocalFormats.current.is24Hour)
    // The dial needs more room than a phone has in landscape.
    val isLow = LocalConfiguration.current.screenHeightDp < 500
    AlertDialog(
        onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onChoose(LocalTime.of(state.hour, state.minute))
                onDismiss()
            }) { Text(stringResource(R.string.ok), fontSize = 16.sp) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel), fontSize = 16.sp) } },
        title = { Text(title, fontSize = 20.sp, lineHeight = 26.sp) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                if (isLow) TimeInput(state) else TimePicker(state)
            }
        },
    )
}

@Composable
private fun Repetition(form: FormState, change: ((FormState) -> FormState) -> Unit) {
    val none = stringResource(R.string.repeat_none)
    val special = form.specialRule?.let { stringResource(R.string.repeat_special) }
    val label: @Composable (Frequency?) -> String = { it?.let { stringResource(it.label) } ?: none }
    ChoiceRow(
        stringResource(R.string.repetition), special ?: form.repeat?.let { ruleText(it) } ?: none, listOf(null) + Frequency.entries, label,
        { frequency -> change { form -> form.withRepeat(frequency?.let { SimpleRule(it, form.repeat?.end ?: RepeatEnd.Never) }) } },
    )
    if (form.repeatEndsBeforeBegin) ErrorText(R.string.repeat_end_before_begin)
}

@Composable
private fun Reminders(form: FormState, max: Int, change: ((FormState) -> FormState) -> Unit, onAdd: () -> Unit) {
    val colors = LocalClearColors.current
    Section(stringResource(R.string.reminders))
    for (minutes in form.reminders) {
        val text = reminderText(minutes, form.allDay)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp)
            IconButton(onClick = { change { it.withReminders(it.reminders - minutes) } }) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_reminder, text), tint = colors.heading)
            }
        }
    }
    if (form.reminders.size >= max) return
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.add_reminder), color = colors.action, fontSize = 16.sp)
        }
        DropdownMenu(open, onDismissRequest = { open = false }, offset = DpOffset(16.dp, 0.dp)) {
            for (minutes in reminderChoices(form.allDay) - form.reminders.toSet()) {
                DropdownMenuItem(
                    text = { Text(reminderText(minutes, form.allDay), fontSize = 16.sp) },
                    onClick = {
                        open = false
                        change { it.withReminders(it.reminders + minutes) }
                        onAdd()
                    },
                )
            }
        }
    }
}

@Composable
private fun More(form: FormState, eventColors: List<Int>, change: ((FormState) -> FormState) -> Unit) {
    if (form.repeat == null && eventColors.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    if (!open) {
        TextButton(onClick = { open = true }, Modifier.padding(start = 4.dp, top = 12.dp)) {
            Text(stringResource(R.string.more), color = LocalClearColors.current.mark, fontSize = 16.sp)
        }
        return
    }
    form.repeat?.let { rule -> RepetitionEnd(rule, form.firstDay) { end -> change { it.withRepeat(rule.copy(end = end)) } } }
    if (eventColors.isEmpty()) return
    Section(stringResource(R.string.color))
    ColorChoice(eventColors, form.color, Modifier.padding(horizontal = 12.dp)) { change { form -> form.withColor(it) } }
    if (form.color != null) {
        TextButton(onClick = { change { it.withColor(null) } }, Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.color_of_calendar), color = LocalClearColors.current.mark, fontSize = 16.sp)
        }
    }
}

private enum class EndKind(val label: Int) { NEVER(R.string.ends_never), ON(R.string.ends_on), AFTER(R.string.ends_after) }

@Composable
private fun RepetitionEnd(rule: SimpleRule, firstDay: LocalDate, onChange: (RepeatEnd) -> Unit) {
    var asks by rememberSaveable { mutableStateOf<EndKind?>(null) }
    val value = when (val end = rule.end) {
        RepeatEnd.Never -> stringResource(R.string.ends_never)
        is RepeatEnd.On -> LocalFormats.current.date(end.last)
        is RepeatEnd.After -> "${LocalFormats.current.number(end.count)}×"
    }
    ChoiceRow(stringResource(R.string.repeat_ends), value, EndKind.entries, { stringResource(it.label) }, {
        if (it == EndKind.NEVER) onChange(RepeatEnd.Never) else asks = it
    })
    when (asks) {
        EndKind.ON -> DayDialog((rule.end as? RepeatEnd.On)?.last ?: firstDay, onDismiss = { asks = null }) { onChange(RepeatEnd.On(it)) }
        EndKind.AFTER -> CountDialog((rule.end as? RepeatEnd.After)?.count ?: 10, onDismiss = { asks = null }) { onChange(RepeatEnd.After(it)) }
        else -> {}
    }
}

@Composable
private fun CountDialog(count: Int, onDismiss: () -> Unit, onChoose: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("$count") }
    val number = text.toIntOrNull()?.takeIf { it in 1..999 }
    AlertDialog(
        onDismiss,
        confirmButton = {
            TextButton(onClick = { onChoose(number!!); onDismiss() }, enabled = number != null) { Text(stringResource(R.string.ok), fontSize = 16.sp) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel), fontSize = 16.sp) } },
        text = {
            OutlinedTextField(
                text, { text = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.times)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
            )
        },
    )
}
