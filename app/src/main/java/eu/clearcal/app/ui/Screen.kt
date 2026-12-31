package eu.clearcal.app.ui

import java.io.Serializable
import java.time.Instant
import java.util.UUID

/** The pages of the app. The open ones are a stack that survives the end of the process. */
sealed interface Screen : Serializable {
    data object Main : Screen {
        private fun readResolve(): Any = Main
    }

    data object Calendars : Screen {
        private fun readResolve(): Any = Calendars
    }

    data object Info : Screen {
        private fun readResolve(): Any = Info
    }

    /** [id] keeps the forms apart, each has a state of its own. */
    data class Form(val start: FormStart, val id: String = UUID.randomUUID().toString()) : Screen

    /** Looks for the occurrence another app means and is then replaced. */
    data class Find(val eventId: Long, val begin: Instant?, val edit: Boolean) : Screen

    data class Event(val eventId: Long, val occurrenceBegin: Instant) : Screen
}
