package eu.clearcal.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.SpannableString
import android.text.style.URLSpan
import android.text.util.Linkify
import android.widget.Toast
import androidx.core.text.HtmlCompat
import eu.clearcal.app.R

/** A piece of [LinkedText.text] that opens [url]. */
data class TextLink(val start: Int, val end: Int, val url: String)

data class LinkedText(val text: String, val links: List<TextLink>)

private val Html = Regex("</?(a|b|i|u|p|br|ul|ol|li|div|span|html|strong|em|font)(\\s[^>]*)?/?>", RegexOption.IGNORE_CASE)

/** Finds web links, mail addresses and phone numbers. Google stores descriptions as HTML: it is shown without its tags. */
fun linkedText(description: String): LinkedText {
    val plain = if (Html.containsMatchIn(description)) {
        HtmlCompat.fromHtml(description.replace("\n", "<br>"), HtmlCompat.FROM_HTML_MODE_COMPACT).trim()
    } else {
        description
    }
    val source = SpannableString(plain)
    fun links() = source.getSpans(0, source.length, URLSpan::class.java).map {
        TextLink(source.getSpanStart(it), source.getSpanEnd(it), it.url)
    }
    // Linkify removes the links that the HTML brought along, so they are read first.
    val own = links().filter { intentFor(it.url) != null }
    Linkify.addLinks(source, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES or Linkify.PHONE_NUMBERS)
    val found = links().filter { link -> own.none { it.start < link.end && link.start < it.end } }
    return LinkedText(source.toString(), (own + found).sortedBy { it.start })
}

/** null for everything a description must not start. A phone number is only dialed, never called. */
fun intentFor(url: String): Intent? {
    val uri = Uri.parse(url)
    return when (uri.scheme?.lowercase()) {
        "http", "https", "geo" -> Intent(Intent.ACTION_VIEW, uri)
        "mailto" -> Intent(Intent.ACTION_SENDTO, uri)
        "tel" -> Intent(Intent.ACTION_DIAL, uri)
        else -> null
    }
}

/** A location that is a link itself, for example of a video call, opens as one, any other in the maps app. */
fun placeUrl(location: String): String {
    val place = location.trim()
    val isLink = place.none(Char::isWhitespace) && Regex("^https?://.+", RegexOption.IGNORE_CASE).matches(place)
    return if (isLink) place else "geo:0,0?q=${Uri.encode(place)}"
}

fun Context.open(url: String) {
    try {
        startActivity(intentFor(url) ?: return)
    } catch (_: ActivityNotFoundException) {
        toast(R.string.no_app)
    } catch (_: SecurityException) {
        toast(R.string.no_app)
    }
}

fun Context.toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

/** For an app that may be gone or refuse. */
fun Context.startOrToast(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        toast(R.string.no_app)
    } catch (_: SecurityException) {
        toast(R.string.no_app)
    }
}
