package eu.clearcal.app.ai

import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.CalendarContract.Events
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearcal.app.data.TestCalendar
import eu.clearcal.app.data.calendarAccess
import eu.clearcal.app.data.settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Calls the functions through Android, as an assistant does. Skipped where Android does not offer them. */
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.BAKLAVA)
class CalendarFunctionsTest {
    @get:Rule val access = calendarAccess()

    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = context.settings()
    private val before = runBlocking { store.settings.first() }
    private val made = lazy { TestCalendar(context.contentResolver) }
    private val calendar by made

    @Before fun offered() = runBlocking {
        // Android takes the functions in some seconds after the installation.
        repeat(20) { if (!canOfferToAssistants(context)) delay(500) }
        assumeTrue("Android does not offer app functions", canOfferToAssistants(context))
    }

    @After fun restore() = runBlocking {
        if (made.isInitialized()) {
            store.update { before }
            offerToAssistants(context, before.assistantAccess)
            calendar.remove()
        }
    }

    private suspend fun allow(allowed: Boolean) {
        store.update { it.copy(assistantAccess = allowed, defaultCalendar = calendar.id, hiddenCalendars = emptySet()) }
        offerToAssistants(context, allowed)
    }

    private fun call(function: String, parameters: String): String {
        val command = arrayOf(
            "cmd", "app_function", "execute-app-function", "--package", context.packageName, "--function", function, "--parameters", parameters,
        )
        val (output, input, errors) = automation.executeShellCommandRwe(command.joinToString(" "))
        // The command waits as long as it could still be given something.
        input.close()
        return listOf(output, errors).joinToString("\n") { ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().readText() }
    }

    private fun titles(): List<String> = context.contentResolver.query(
        Events.CONTENT_URI, arrayOf(Events.TITLE), "${Events.CALENDAR_ID} = ?", arrayOf("${calendar.id}"), null,
    )!!.use { cursor -> List(cursor.count) { cursor.moveToNext(); cursor.getString(0) } }

    @Test fun createsAndLists() = runBlocking {
        allow(true)
        val created = call(CalendarFunctionService.FUNCTION_ID_CREATE_EVENT, """{"title":"Dentist","start":"2031-03-04T15:00"}""")
        assertEquals(created, listOf("Dentist"), titles())
        val listed = call(CalendarFunctionService.FUNCTION_ID_LIST_EVENTS, """{"firstDay":"2031-03-04","lastDay":"2031-03-04"}""")
        assertTrue(listed, "Dentist" in listed && "2031-03-04T16:00" in listed)
    }

    @Test fun refusesWhileOff() = runBlocking {
        calendar.event()
        allow(false)
        val created = call(CalendarFunctionService.FUNCTION_ID_CREATE_EVENT, """{"title":"Secret","start":"2031-03-04T15:00"}""")
        assertFalse(created, "Secret" in titles())
        val listed = call(CalendarFunctionService.FUNCTION_ID_LIST_EVENTS, """{"firstDay":"2026-12-01","lastDay":"2026-12-01"}""")
        assertFalse(listed, "Dentist" in listed)
    }
}
