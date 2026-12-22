package eu.clearcal.app

import android.Manifest
import android.content.Context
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
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.clearcal.app.data.DataStoreSettings
import eu.clearcal.app.data.PhoneCalendarSource
import eu.clearcal.app.ui.AppScreen
import eu.clearcal.app.ui.CalendarsScreen
import eu.clearcal.app.ui.PermissionScreen
import eu.clearcal.app.ui.ProvideFormats
import eu.clearcal.app.ui.theme.ClearCalTheme
import java.time.Instant
import java.time.ZoneId

private val startOverIfDamaged = ReplaceFileCorruptionHandler { emptyPreferences() }

private val Context.settingsStore by preferencesDataStore("settings", startOverIfDamaged)

/** Kept out of the Android backup, see res/xml. */
private val Context.deviceStore by preferencesDataStore("device", startOverIfDamaged)

class MainActivity : ComponentActivity() {
    /** Created only once there is calendar access, because without it changes cannot be observed. */
    private val viewModel: CalendarViewModel by viewModels {
        val app = applicationContext
        viewModelFactory {
            initializer {
                CalendarViewModel(PhoneCalendarSource(app), DataStoreSettings(app.settingsStore, app.deviceStore)) {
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
                    var showCalendars by rememberSaveable { mutableStateOf(false) }
                    // Kept here, so that the agenda stays where it was while the calendars are open.
                    val agenda = rememberLazyListState()
                    ProvideFormats(viewModel) {
                        if (showCalendars) {
                            BackHandler { showCalendars = false }
                            CalendarsScreen(viewModel, onBack = { showCalendars = false })
                        } else {
                            AppScreen(viewModel, agenda, onOpenCalendars = { showCalendars = true })
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkAccess()
    }

    private fun checkAccess() {
        hasAccess = checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    }
}
