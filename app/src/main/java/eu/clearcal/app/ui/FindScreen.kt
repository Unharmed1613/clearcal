package eu.clearcal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.clearcal.app.CalendarViewModel
import eu.clearcal.app.R
import eu.clearcal.app.ui.theme.LocalClearColors

/** Empty for the moment it takes to find the event. One that cannot be changed is only shown. */
@Composable
fun FindScreen(viewModel: CalendarViewModel, page: Screen.Find, onFound: (Screen) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(page) {
        val details = viewModel.find(page.eventId, page.begin)
        when {
            details == null -> {
                context.toast(R.string.event_gone)
                onBack()
            }
            page.edit && details.writable -> onFound(Screen.Form(FormStart.Edit(details)))
            else -> onFound(Screen.Event(details.eventId, details.occurrenceBegin))
        }
    }
    Box(Modifier.fillMaxSize().background(LocalClearColors.current.page))
}
