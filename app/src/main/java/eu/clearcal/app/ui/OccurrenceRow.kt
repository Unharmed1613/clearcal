package eu.clearcal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearcal.app.R
import eu.clearcal.app.core.Occurrence
import eu.clearcal.app.core.timeOn
import eu.clearcal.app.ui.theme.LocalClearColors
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun titleOf(occurrence: Occurrence): String = occurrence.title.ifBlank { stringResource(R.string.no_title) }

/** One occurrence in a list, with the time it has on [day]. */
@Composable
fun OccurrenceRow(occurrence: Occurrence, day: LocalDate, zone: ZoneId, onOpen: (Occurrence) -> Unit) {
    val colors = LocalClearColors.current
    val time = timeText(occurrence.span.timeOn(day, zone))
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(occurrence) }.height(IntrinsicSize.Min).heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.fillMaxHeight().width(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(occurrence.color))) {}
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                titleOf(occurrence), color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp,
                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val place = occurrence.location.lineSequence().filter { it.isNotBlank() }.joinToString(", ")
            Text(
                if (place.isEmpty()) time else "$time · $place", color = colors.body, fontSize = 14.sp, lineHeight = 19.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
