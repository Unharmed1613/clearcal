package eu.clearcal.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearcal.app.R
import eu.clearcal.app.core.Task
import eu.clearcal.app.ui.theme.LocalClearColors
import java.time.LocalDate

/** A task in the agenda: the circle checks it off, the rest opens it. */
@Composable
fun TaskRow(task: Task, today: LocalDate, onCheck: (Task) -> Unit, onOpen: () -> Unit) {
    val colors = LocalClearColors.current
    val formats = LocalFormats.current
    val title = task.title.ifBlank { stringResource(R.string.no_title) }
    val check = stringResource(R.string.check_off, title)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).heightIn(min = 52.dp).padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The circle stays where the bars of the events are, its touch target reaches into the margin.
        Box(
            Modifier.padding(start = 2.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Checkbox) { onCheck(task) }
                .semantics { contentDescription = check },
            Alignment.Center,
        ) { Box(Modifier.size(20.dp).border(2.dp, Color(task.color), CircleShape)) }
        Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
            Text(
                title, color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp,
                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val kind = if (task.due < today) stringResource(R.string.due_on, formats.date(task.due, today)) else stringResource(R.string.task)
            val time = task.time?.let(formats::time)
            Text(
                if (time == null) kind else "$kind · $time", color = colors.body, fontSize = 14.sp, lineHeight = 19.sp,
            )
        }
    }
}
