package eu.clearcal.app.ui

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearcal.app.R
import eu.clearcal.app.info.ThisApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class LanguagesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** What a phone may be set to, and the language of the texts it gets. */
    private val phones = mapOf(
        "en-US" to "en", "de-DE" to "de", "es-MX" to "es", "fr-CA" to "fr", "hi-IN" to "hi", "id-ID" to "id", "it-IT" to "it", "nl-BE" to "nl",
        "pl-PL" to "pl", "pt-BR" to "pt", "pt-PT" to "pt", "ru-RU" to "ru", "sl-SI" to "sl", "tr-TR" to "tr", "uk-UA" to "uk", "ar-EG" to "ar",
        "ar-AE" to "ar", "zh-CN" to "zh-Hans", "zh-SG" to "zh-Hans", "zh-TW" to "zh-Hant", "zh-HK" to "zh-Hant", "sv-SE" to "en",
    )

    private fun on(phone: String): Context = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { setLocales(LocaleList(Locale.forLanguageTag(phone))) },
    )

    @Test fun everyPhoneGetsItsLanguage() {
        for ((phone, language) in phones) assertEquals(phone, language, on(phone).getString(R.string.language))
    }

    @Test fun datesAreInTheLanguageOfTheTexts() {
        val day = LocalDate.of(2027, 1, 12)
        for ((phone, language) in phones) {
            val locale = Locale.forLanguageTag(language)
            for (is24Hour in listOf(true, false)) {
                val own = formatsOf(on(phone))
                val formats = Formats(own.locale, is24Hour, own.region)
                assertEquals(phone, locale.language, formats.locale.language)
                val texts = listOf(
                    formats.time(LocalTime.of(15, 5)), formats.hour(15), formats.month(day), formats.date(day), formats.plainDate(day),
                    formats.mediumDate(day), formats.date(day, day), formats.shortWeekday(DayOfWeek.TUESDAY), formats.weekday(DayOfWeek.TUESDAY),
                )
                for (text in texts) assertTrue("$phone: $texts", text.isNotBlank())
            }
        }
    }

    @Test fun digitsAreTheSameInDatesAndTexts() {
        for (phone in phones.keys) {
            val there = on(phone)
            val formats = formatsOf(there)
            val number = formats.number(12)
            assertEquals(phone, number, there.getString(R.string.week_number, 12).filter(Char::isDigit))
            assertTrue(phone, number in formats.date(LocalDate.of(2027, 1, 12)))
        }
    }

    @Test fun infoPageKnowsEveryLanguage() {
        for (phone in phones.keys) {
            val folder = on(phone).getString(R.string.info_page_language)
            assertTrue("$phone: $folder", folder in ThisApp.websiteLanguages)
            assertFalse(phone, phones[phone] != "en" && folder == "en")
        }
    }
}
