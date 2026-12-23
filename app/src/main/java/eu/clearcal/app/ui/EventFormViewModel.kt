package eu.clearcal.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearcal.app.Now
import eu.clearcal.app.core.EventDetails
import eu.clearcal.app.core.EventDraft
import eu.clearcal.app.core.FormState
import eu.clearcal.app.core.Mark
import eu.clearcal.app.core.PhoneCalendar
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.core.Span
import eu.clearcal.app.core.TitleReading
import eu.clearcal.app.core.changedFields
import eu.clearcal.app.core.days
import eu.clearcal.app.core.editForm
import eu.clearcal.app.core.editScopes
import eu.clearcal.app.core.endsBeforeBegin
import eu.clearcal.app.core.merge
import eu.clearcal.app.core.newForm
import eu.clearcal.app.core.repeatEndsBeforeBegin
import eu.clearcal.app.core.toDraft
import eu.clearcal.app.core.withCalendar
import eu.clearcal.app.core.withColor
import eu.clearcal.app.core.withText
import eu.clearcal.app.core.withoutMark
import eu.clearcal.app.data.CalendarSource
import eu.clearcal.app.data.EventStore
import eu.clearcal.app.data.SaveResult
import eu.clearcal.app.data.Settings
import eu.clearcal.app.data.SettingsStore
import eu.clearcal.app.data.colored
import eu.clearcal.app.data.defaultCalendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalDateTime

sealed interface FormStart : Serializable {
    /** [prefilled] comes from another app; its calendar and reminders are not set. */
    data class New(val day: LocalDate, val prefilled: EventDraft? = null) : FormStart

    data class Edit(val details: EventDetails) : FormStart
}

/** What the form waits for. */
sealed interface FormStep {
    data object Editing : FormStep

    /** [resets]: how many occurrences changed or deleted on their own would be lost. */
    data class AskScope(val scopes: List<SeriesScope>, val resets: Map<SeriesScope, Int>) : FormStep
    data object AskOverwrite : FormStep
    data object Gone : FormStep

    /** The series is still there. */
    data object OccurrenceGone : FormStep
    data object Failed : FormStep
    data object NoCalendar : FormStep

    /** Saved, on this day. */
    data class Done(val day: LocalDate) : FormStep
}

private const val FORM = "form"

class EventFormViewModel(
    private val start: FormStart,
    private val events: EventStore,
    source: CalendarSource,
    settings: SettingsStore,
    private val saved: SavedStateHandle,
    private val clock: () -> Now,
) : ViewModel() {
    private val _state = MutableStateFlow<FormState?>(saved[FORM])

    /** null until loaded. */
    val state: StateFlow<FormState?> = _state.asStateFlow()

    private val _step = MutableStateFlow<FormStep>(FormStep.Editing)
    val step: StateFlow<FormStep> = _step.asStateFlow()

    private val _calendars = MutableStateFlow(emptyList<PhoneCalendar>())

    /** Only those that can be written. */
    val calendars: StateFlow<List<PhoneCalendar>> = _calendars.asStateFlow()

    private val _colors = MutableStateFlow(emptyList<Int>())

    /** Those an event of the chosen calendar can have. */
    val colors: StateFlow<List<Int>> = _colors.asStateFlow()

    /** An occurrence changed on its own belongs to the rule of its series. */
    val canRepeat: Boolean = (start as? FormStart.Edit)?.details?.seriesId == null
    val canChangeCalendar: Boolean = (start as? FormStart.Edit)?.details?.canChangeCalendar ?: true

    private var isSaving = false
    private var scope: SeriesScope? = null

    init {
        viewModelScope.launch {
            val all = source.calendars()
            val chosen = settings.settings.first()
            _calendars.value = all.filter { it.writable }.map(chosen::colored)
            if (_state.value == null) start(all, chosen)
            _state.value?.let { _colors.value = events.eventColors(it.calendarId) }
        }
    }

    private fun start(all: List<PhoneCalendar>, chosen: Settings) {
        val now = clock()
        when (start) {
            is FormStart.Edit -> keep(editForm(start.details, now.zone, localNow()))
            is FormStart.New -> {
                val calendar = chosen.defaultCalendar(all)
                if (calendar == null) {
                    _step.value = FormStep.NoCalendar
                    return
                }
                val prefilled = start.prefilled?.let {
                    val reminder = if (it.span is Span.AllDay) chosen.allDayReminder else chosen.timedReminder
                    it.copy(calendarId = calendar.id, reminders = listOfNotNull(reminder))
                }
                keep(newForm(start.day, localNow(), now.zone, calendar.id, chosen.timedReminder, chosen.allDayReminder, prefilled))
            }
        }
    }

    fun change(change: (FormState) -> FormState) {
        _state.value?.let { keep(change(it)) }
    }

    /** An event color the other calendar does not know goes. */
    fun choose(calendar: PhoneCalendar) {
        if (!canChangeCalendar) return
        change { it.withCalendar(calendar) }
        viewModelScope.launch {
            val colors = events.eventColors(calendar.id)
            if (_state.value?.calendarId != calendar.id) return@launch
            _colors.value = colors
            change { if (it.color == null || it.color in colors) it else it.withColor(null) }
        }
    }

    fun type(text: String, reading: TitleReading) = change { it.withText(text, localNow(), reading) }

    fun removeMark(mark: Mark, reading: TitleReading) = change { it.withoutMark(mark, localNow(), reading) }

    /** Back to the form after a question. */
    fun dismiss() {
        if (!isSaving && _step.value !is FormStep.Done) _step.value = FormStep.Editing
    }

    /** [overwrite]: write the fields changed here over what was changed elsewhere. */
    fun save(scope: SeriesScope? = null, overwrite: Boolean = false) {
        if (scope != null) this.scope = scope
        else if (!overwrite) this.scope = null
        write { form -> if (start is FormStart.Edit) update(start.details, form, overwrite) else create(form) }
    }

    /** After the event was deleted elsewhere. One occurrence does not become a second series. */
    fun saveAsNew() {
        val isSingle = _step.value == FormStep.OccurrenceGone || scope == SeriesScope.THIS
        write { create(it, isSingle) }
    }

    private fun write(step: suspend (FormState) -> FormStep) {
        val form = _state.value ?: return
        if (isSaving || _step.value is FormStep.Done || form.endsBeforeBegin || form.repeatEndsBeforeBegin) return
        isSaving = true
        viewModelScope.launch {
            try {
                _step.value = step(form)
            } finally {
                isSaving = false
            }
        }
    }

    private suspend fun create(form: FormState, isSingle: Boolean = false): FormStep {
        val draft = form.toDraft(isNew = true).let { if (isSingle) it.copy(rule = null) else it }
        return if (events.create(draft) == null) FormStep.Failed else done(draft)
    }

    private suspend fun update(details: EventDetails, form: FormState, overwrite: Boolean): FormStep {
        val draft = form.toDraft(isNew = false)
        if (changedFields(details.draft, draft).isEmpty()) return done(draft)
        val chosen = scope ?: when {
            details.seriesId != null -> SeriesScope.THIS
            !details.isSeries -> SeriesScope.ALL
            else -> {
                val scopes = editScopes(details, draft)
                return FormStep.AskScope(scopes, scopes.associateWith { events.resetCount(details, draft, it) })
            }
        }
        val result = if (overwrite) {
            // Without it, update knows whether only the occurrence is gone.
            val current = events.current(details)
            if (current == null) events.update(details, draft, chosen) else events.update(current, merge(details.draft, current.draft, draft), chosen)
        } else {
            events.update(details, draft, chosen)
        }
        return when (result) {
            SaveResult.SAVED -> done(draft)
            SaveResult.CHANGED_ELSEWHERE -> FormStep.AskOverwrite
            SaveResult.GONE -> FormStep.Gone
            SaveResult.OCCURRENCE_GONE -> FormStep.OccurrenceGone
            SaveResult.NOT_WRITABLE, SaveResult.FAILED -> FormStep.Failed
        }
    }

    private fun done(draft: EventDraft) = FormStep.Done(draft.span.days(clock().zone).start)

    private fun keep(form: FormState) {
        _state.value = form
        saved[FORM] = form
    }

    private fun localNow(): LocalDateTime = clock().run { time.atZone(zone).toLocalDateTime() }
}
