package eu.clearcal.app.ui

import java.io.Serializable
import java.time.Instant

/** The pages of the app. The open ones are a stack that survives the end of the process. */
sealed interface Screen : Serializable {
    data object Main : Screen {
        private fun readResolve(): Any = Main
    }

    data object Calendars : Screen {
        private fun readResolve(): Any = Calendars
    }

    data class Event(val eventId: Long, val occurrenceBegin: Instant) : Screen
}
