package eu.clearcal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.clearcal.app.R
import eu.clearcal.app.core.ColorName
import eu.clearcal.app.core.colorName
import eu.clearcal.app.core.textOn

private val ColorName.label: Int
    get() = when (this) {
        ColorName.RED -> R.string.color_red
        ColorName.ORANGE -> R.string.color_orange
        ColorName.YELLOW -> R.string.color_yellow
        ColorName.GREEN -> R.string.color_green
        ColorName.TURQUOISE -> R.string.color_turquoise
        ColorName.BLUE -> R.string.color_blue
        ColorName.VIOLET -> R.string.color_violet
        ColorName.PINK -> R.string.color_pink
        ColorName.GRAY -> R.string.color_gray
    }

/** Circles to choose from. The number keeps apart what has the same name. */
@Composable
fun ColorChoice(colors: List<Int>, chosen: Int?, modifier: Modifier = Modifier, onChoose: (Int) -> Unit) {
    FlowRow(modifier.selectableGroup(), Arrangement.spacedBy(4.dp)) {
        colors.forEachIndexed { index, color ->
            val label = stringResource(R.string.color_number, stringResource(colorName(color).label), index + 1, colors.size)
            Box(
                Modifier.size(48.dp).clip(CircleShape).selectable(color == chosen, role = Role.RadioButton) { onChoose(color) }
                    .semantics { contentDescription = label },
                Alignment.Center,
            ) {
                Box(Modifier.size(36.dp).background(Color(color), CircleShape), Alignment.Center) {
                    if (color == chosen) Icon(painterResource(R.drawable.ic_check), null, tint = Color(textOn(color)))
                }
            }
        }
    }
}
