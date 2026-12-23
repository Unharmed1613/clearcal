package eu.clearcal.app

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.clearcal.app.core.beginInstant
import eu.clearcal.app.data.PhoneCalendarSource
import eu.clearcal.app.data.PhoneEventStore
import eu.clearcal.app.data.settings
import eu.clearcal.app.reminders.checkReminders
import eu.clearcal.app.ui.AppScreen
import eu.clearcal.app.ui.CALENDAR_ACCESS
import eu.clearcal.app.ui.CalendarsScreen
import eu.clearcal.app.ui.EventFormScreen
import eu.clearcal.app.ui.EventScreen
import eu.clearcal.app.ui.FormStart
import eu.clearcal.app.ui.PermissionScreen
import eu.clearcal.app.ui.ProvideFormats
import eu.clearcal.app.ui.Screen
import eu.clearcal.app.ui.theme.ClearCalTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    /** Created only once there is calendar access, because without it changes cannot be observed. */
    private val viewModel: CalendarViewModel by viewModels {
        val app = applicationContext
        viewModelFactory {
            initializer {
                CalendarViewModel(PhoneCalendarSource(app), app.settings(), PhoneEventStore(app)) {
                    Now(Instant.now(), ZoneId.systemDefault())
                }
            }
        }
    }

    private var hasAccess by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ClearCalTheme {
                if (!hasAccess) {
                    PermissionScreen(onResult = ::checkAccess)
                } else {
                    var pages by rememberSaveable { mutableStateOf(arrayListOf<Screen>(Screen.Main)) }
                    fun open(page: Screen) {
                        pages = ArrayList(pages + page)
                    }
                    fun back() {
                        if (pages.size > 1) pages = ArrayList(pages.dropLast(1))
                    }
                    // Kept here, so that the agenda stays where it was while another page is open.
                    val agenda = rememberLazyListState()
                    ProvideFormats(viewModel) {
                        BackHandler(enabled = pages.size > 1) { back() }
                        when (val page = pages.last()) {
                            Screen.Main -> AppScreen(
                                viewModel, agenda, onOpenCalendars = { open(Screen.Calendars) },
                                onOpen = { open(Screen.Event(it.eventId, it.span.beginInstant)) },
                                onAdd = { open(Screen.Form(FormStart.New(it))) },
                            )
                            Screen.Calendars -> CalendarsScreen(viewModel, onBack = ::back)
                            is Screen.Event -> EventScreen(
                                viewModel, page, onBack = ::back, onEdit = { open(Screen.Form(FormStart.Edit(it))) },
                            )
                            is Screen.Form -> EventFormScreen(viewModel, page, onClose = ::back) { day ->
                                viewModel.goTo(day)
                                pages = arrayListOf(Screen.Main)
                            }
                        }
                    }
                }
            }
        }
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
