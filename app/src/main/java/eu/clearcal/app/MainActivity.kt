package eu.clearcal.app

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.clearcal.app.core.beginInstant
import eu.clearcal.app.core.days
import eu.clearcal.app.data.CleartasksSource
import eu.clearcal.app.data.PhoneCalendarSource
import eu.clearcal.app.data.PhoneEventStore
import eu.clearcal.app.data.settings
import eu.clearcal.app.info.InfoScreen
import eu.clearcal.app.info.ThisApp
import eu.clearcal.app.reminders.checkReminders
import eu.clearcal.app.ui.AppScreen
import eu.clearcal.app.ui.CALENDAR_ACCESS
import eu.clearcal.app.ui.CalendarsScreen
import eu.clearcal.app.ui.EventFormScreen
import eu.clearcal.app.ui.EventScreen
import eu.clearcal.app.ui.FindScreen
import eu.clearcal.app.ui.FormStart
import eu.clearcal.app.ui.PermissionScreen
import eu.clearcal.app.ui.ProvideFormats
import eu.clearcal.app.ui.Screen
import eu.clearcal.app.ui.theme.ClearCalTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val OPENED = "opened"

/** A page opened from outside stands alone, so back leads to the app it came from. */
private fun startPage(request: IntentRequest?): Screen = when (request) {
    is IntentRequest.ShowEvent -> Screen.Find(request.eventId, request.begin, edit = false)
    is IntentRequest.EditEvent -> Screen.Find(request.eventId, request.begin, edit = true)
    is IntentRequest.NewEvent -> Screen.Form(FormStart.New(LocalDate.now(), request.prefilled))
    is IntentRequest.ShowDay, null -> Screen.Main
}

class MainActivity : ComponentActivity() {
    /** Created only once there is calendar access, because without it changes cannot be observed. */
    private val viewModel: CalendarViewModel by viewModels {
        val app = applicationContext
        viewModelFactory {
            initializer {
                CalendarViewModel(PhoneCalendarSource(app), app.settings(), PhoneEventStore(app), taskSource = CleartasksSource(app)) {
                    Now(Instant.now(), ZoneId.systemDefault())
                }
            }
        }
    }

    private var hasAccess by mutableStateOf(false)

    /** What this activity was opened for, until its page is open. */
    private var request: IntentRequest? = null
    private var isOpened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        isOpened = savedInstanceState?.getBoolean(OPENED) == true
        // Coming back through the recent apps is not a second call.
        val isRecent = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!isOpened && !isRecent) request = readIntent(intent, Now(Instant.now(), ZoneId.systemDefault()))
        setContent {
            ClearCalTheme {
                if (!hasAccess) {
                    PermissionScreen(onResult = ::checkAccess)
                } else {
                    var pages by rememberSaveable { mutableStateOf(arrayListOf(startPage(request))) }
                    LaunchedEffect(Unit) {
                        (request as? IntentRequest.ShowDay)?.let { viewModel.goTo(it.day) }
                        isOpened = true
                    }
                    fun open(page: Screen) {
                        pages = ArrayList(pages + page)
                    }
                    fun back() {
                        // The only page was opened by another app, which is behind it.
                        if (pages.size > 1) pages = ArrayList(pages.dropLast(1)) else finish()
                    }
                    // Kept here, so that the agenda stays where it was while another page is open.
                    val agenda = rememberLazyListState()
                    ProvideFormats(viewModel) {
                        BackHandler(enabled = pages.size > 1) { back() }
                        when (val page = pages.last()) {
                            Screen.Main -> AppScreen(
                                viewModel, agenda, onOpenCalendars = { open(Screen.Calendars) }, onOpenInfo = { open(Screen.Info) },
                                onOpen = { open(Screen.Event(it.eventId, it.span.beginInstant)) },
                                onAdd = { open(Screen.Form(FormStart.New(it))) },
                            )
                            Screen.Calendars -> CalendarsScreen(viewModel, onBack = ::back)
                            Screen.Info -> InfoScreen(ThisApp, onBack = ::back)
                            is Screen.Event -> EventScreen(
                                viewModel, page, onBack = ::back,
                                // Undo is offered on the main page only.
                                onDeleted = {
                                    if (pages.first() != Screen.Main) viewModel.goTo(it.draft.span.days(ZoneId.systemDefault()).start)
                                    pages = arrayListOf(Screen.Main)
                                },
                                onEdit = { open(Screen.Form(FormStart.Edit(it))) },
                            )
                            is Screen.Find -> FindScreen(viewModel, page, { pages = ArrayList(pages.dropLast(1) + it) }, ::back)
                            is Screen.Form -> EventFormScreen(viewModel, page, onClose = ::back) { day ->
                                if (pages.first() == Screen.Main) {
                                    viewModel.goTo(day)
                                    pages = arrayListOf(Screen.Main)
                                } else {
                                    finish()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(OPENED, isOpened)
    }

    override fun onResume() {
        super.onResume()
        checkAccess()
        // Whatever did not wake clearcal in time.
        lifecycleScope.launch { checkReminders(applicationContext) }
    }

    private fun checkAccess() {
        hasAccess = CALENDAR_ACCESS.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }
}
