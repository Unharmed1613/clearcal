package eu.clearcal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearcal.app.R
import eu.clearcal.app.ui.theme.LocalClearColors

/** The top line of every page but the calendar views. */
@Composable
fun PageBar(
    title: String, onBack: () -> Unit, icon: Int = R.drawable.ic_back, iconText: Int = R.string.back, actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = LocalClearColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(painterResource(icon), stringResource(iconText), tint = colors.heading)
        }
        Text(
            title, Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() }, color = colors.heading,
            fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold,
        )
        actions()
    }
}

@Composable
fun Section(title: String) {
    Text(
        title, Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp).semantics { heading() },
        color = LocalClearColors.current.mark, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun Note(text: String) {
    Text(
        text, Modifier.padding(horizontal = 16.dp, vertical = 16.dp), color = LocalClearColors.current.body,
        fontSize = 14.sp, lineHeight = 20.sp,
    )
}

/** The whole row switches. [quiet] for switches listed one below another, which would be a column of navy. */
@Composable
fun SwitchRow(checked: Boolean, onChange: (Boolean) -> Unit, quiet: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val colors = LocalClearColors.current
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        Switch(
            checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = if (quiet) colors.tint else colors.action,
                checkedThumbColor = if (quiet) colors.heading else colors.onAction,
                uncheckedTrackColor = colors.soft, uncheckedThumbColor = colors.outline, uncheckedBorderColor = colors.outline,
            ),
        )
    }
}

/** Shows what is chosen and opens the choices as a menu. */
@Composable
fun <T> ChoiceRow(
    label: String, value: String, choices: List<T>, text: @Composable (T) -> String, onChoose: (T) -> Unit,
    enabled: Boolean = true, mark: (@Composable (T) -> Unit)? = null,
) {
    val colors = LocalClearColors.current
    var open by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier.fillMaxWidth().clickable(enabled, role = Role.DropdownList) { open = true }
                .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(label, color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp)
            Text(value, color = colors.body, fontSize = 14.sp, lineHeight = 19.sp)
        }
        DropdownMenu(open, onDismissRequest = { open = false }, offset = DpOffset(16.dp, 0.dp)) {
            for (choice in choices) {
                DropdownMenuItem(
                    text = { Text(text(choice), fontSize = 16.sp) },
                    leadingIcon = mark?.let { { it(choice) } },
                    onClick = {
                        open = false
                        onChoose(choice)
                    },
                )
            }
        }
    }
}

@Composable
fun CalendarDot(color: Int) {
    Box(Modifier.size(16.dp).background(Color(color), CircleShape))
}
