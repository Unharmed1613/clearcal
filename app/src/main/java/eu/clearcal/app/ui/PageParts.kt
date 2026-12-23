package eu.clearcal.app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearcal.app.R
import eu.clearcal.app.ui.theme.LocalClearColors

/** The top line of every page but the calendar views. */
@Composable
fun PageBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val colors = LocalClearColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = colors.heading)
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

/** The whole row switches. */
@Composable
fun SwitchRow(checked: Boolean, onChange: (Boolean) -> Unit, content: @Composable RowScope.() -> Unit) {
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
                checkedTrackColor = colors.action, checkedThumbColor = colors.onAction,
                uncheckedTrackColor = colors.soft, uncheckedThumbColor = colors.mark, uncheckedBorderColor = colors.mark,
            ),
        )
    }
}
