package eu.clearcal.app.ai

import android.content.Context
import android.os.OutcomeReceiver
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionNotSupportedException
import eu.clearcal.app.Now
import eu.clearcal.app.data.PhoneCalendarSource
import eu.clearcal.app.data.PhoneEventStore
import eu.clearcal.app.data.settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume

/** An event in the calendar. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class CalendarEvent(
    /** The title. */
    val title: String,
    /** Local start, like "2026-12-31T19:00", or only the date "2026-12-31" for an all-day event. */
    val start: String,
    /** Local end, in the same form. For an all-day event it is the last day. */
    val end: String,
    /** Whether it lasts whole days. */
    val isAllDay: Boolean,
    /** Where it takes place, may be empty. */
    val location: String,
    /** The name of the calendar it is in. */
    val calendar: String,
)

private fun FoundEvent.shared() = CalendarEvent(title, start, end, isAllDay, location, calendar)

@RequiresApi(36)
@AppFunctionServiceEntryPoint(serviceName = "CalendarFunctionService", appFunctionXmlFileName = "calendar_functions")
abstract class BaseCalendarFunctionService : AppFunctionService() {
    private val calendar by lazy {
        AssistantCalendar(PhoneCalendarSource(applicationContext), applicationContext.settings(), PhoneEventStore(applicationContext)) {
            Now(Instant.now(), ZoneId.systemDefault())
        }
    }

    /**
     * Lists the events of the user's calendars between two days, both included.
     *
     * @param firstDay The first day, like "2026-12-31".
     * @param lastDay The last day, like "2027-01-07". At most a year after the first.
     * @return The events in the order of their days.
     */
    @AppFunctionDeclaration(isEnabled = false, isDescribedByKDoc = true)
    suspend fun listEvents(firstDay: String, lastDay: String): List<CalendarEvent> =
        answer { calendar.list(firstDay, lastDay).map { it.shared() } }

    /**
     * Adds an event to the user's default calendar.
     *
     * @param title The title of the event.
     * @param start Local start like "2026-12-31T19:00", or only a date like "2026-12-31" for an all-day event.
     * @param end Local end in the same form as the start. Without it a timed event lasts an hour, an all-day event one day.
     * @param location Where it takes place.
     * @param description Notes about the event.
     * @return The event as it was saved.
     */
    @AppFunctionDeclaration(isEnabled = false, isDescribedByKDoc = true)
    suspend fun createEvent(
        title: String,
        start: String,
        end: String? = null,
        location: String? = null,
        description: String? = null,
    ): CalendarEvent = answer { calendar.create(title, start, end, location, description).shared() }

    /** Functions start on the main thread, and the assistant should learn why one failed. */
    private suspend fun <T> answer(work: suspend () -> T): T = withContext(Dispatchers.IO) {
        try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AssistantOff) {
            throw AppFunctionNotSupportedException(e.message)
        } catch (e: IllegalArgumentException) {
            throw AppFunctionInvalidArgumentException(e.message)
        }
    }
}

/** false where Android has not taken in the functions, as on Android 16 without its later updates. */
@RequiresApi(36)
suspend fun canOfferToAssistants(context: Context): Boolean {
    val manager = context.getSystemService(android.app.appfunctions.AppFunctionManager::class.java) ?: return false
    return suspendCancellableCoroutine { answer ->
        manager.isAppFunctionEnabled(
            CalendarFunctionService.FUNCTION_ID_LIST_EVENTS, context.mainExecutor,
            object : OutcomeReceiver<Boolean, Exception> {
                override fun onResult(result: Boolean) = answer.resume(true)
                override fun onError(error: Exception) = answer.resume(false)
            },
        )
    }
}

/** Android keeps whether the functions are offered. */
@RequiresApi(36)
suspend fun offerToAssistants(context: Context, offered: Boolean) {
    val state = if (offered) AppFunctionManager.APP_FUNCTION_STATE_ENABLED else AppFunctionManager.APP_FUNCTION_STATE_DISABLED
    try {
        val manager = AppFunctionManager.getInstance(context) ?: return
        manager.setAppFunctionEnabled(CalendarFunctionService.FUNCTION_ID_LIST_EVENTS, state)
        manager.setAppFunctionEnabled(CalendarFunctionService.FUNCTION_ID_CREATE_EVENT, state)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Android may not have indexed the functions yet. The switch is checked again in every call.
        Log.w("Assistants", "Cannot set the functions", e)
    }
}
