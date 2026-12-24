package eu.clearcal.app.ui

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksTest {
    private fun links(text: String) = linkedText(text).run { links.map { this.text.substring(it.start, it.end) to it.url } }

    @Test fun findsLinksMailAndPhone() = assertEquals(
        listOf("https://example.org/a" to "https://example.org/a", "me@example.org" to "mailto:me@example.org", "+49 30 901820" to "tel:+4930901820"),
        links("See https://example.org/a or me@example.org or +49 30 901820"),
    )

    @Test fun htmlLosesItsTagsAndKeepsItsLinks() {
        val text = linkedText("Hello<br>open <a href=\"https://example.org/x\">this page</a>\nBye")
        assertEquals("Hello\nopen this page\nBye", text.text)
        assertEquals(listOf(TextLink(11, 20, "https://example.org/x")), text.links)
    }

    @Test fun plainTextWithBracketsStays() = assertEquals("1 < 2 and 3 > 2", linkedText("1 < 2 and 3 > 2").text)

    @Test fun onlyHarmlessLinksOpen() {
        assertEquals(Intent.ACTION_DIAL, intentFor("tel:123")!!.action)
        for (url in listOf("intent:#Intent;end", "file:///sdcard/a", "javascript:alert(1)", "content://x", "x")) assertNull(url, intentFor(url))
        assertEquals(emptyList<TextLink>(), linkedText("<a href=\"intent:#Intent;end\">tap</a>").links)
    }

    @Test fun placesOpenInMapsUnlessTheyAreLinks() {
        assertEquals("geo:0,0?q=Main%20Street%201%2C%20Berlin", placeUrl("Main Street 1, Berlin"))
        assertEquals("https://meet.example.org/abc", placeUrl(" https://meet.example.org/abc "))
    }
}
