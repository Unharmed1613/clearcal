package eu.clearcal.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearcal.app.R
import eu.clearcal.app.core.SeriesScope
import eu.clearcal.app.ui.theme.LocalClearColors

private val SeriesScope.label: Int
    get() = when (this) {
        SeriesScope.THIS -> R.string.scope_this
        SeriesScope.THIS_AND_FOLLOWING -> R.string.scope_following
        SeriesScope.ALL -> R.string.scope_all
    }

/** Which events of a series are meant. [resets]: how many that were changed on their own would be lost. */
@Composable
fun SeriesDialog(title: String, scopes: List<SeriesScope>, resets: Map<SeriesScope, Int>, onDismiss: () -> Unit, onChoose: (SeriesScope) -> Unit) {
    val colors = LocalClearColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel), fontSize = 16.sp) } },
        title = { Text(title, fontSize = 20.sp, lineHeight = 26.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (scope in scopes) {
                    Column(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { onChoose(scope) }.heightIn(min = 56.dp).padding(vertical = 8.dp),
                        Arrangement.Center,
                    ) {
                        Text(stringResource(scope.label), color = colors.heading, fontSize = 16.sp, lineHeight = 21.sp)
                        val count = resets[scope] ?: 0
                        if (count > 0) {
                            Text(
                                pluralStringResource(R.plurals.scope_resets, count, count), color = colors.body, fontSize = 14.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
            }
        },
    )
}

/** A question with two answers, or a message with one. */
@Composable
fun Question(text: String, yes: String, onYes: () -> Unit, no: String? = null, onNo: () -> Unit = {}, onDismiss: () -> Unit = onNo) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onYes) { Text(yes, fontSize = 16.sp) } },
        dismissButton = no?.let { { TextButton(onNo) { Text(it, fontSize = 16.sp) } } },
        text = { Text(text, color = LocalClearColors.current.heading, fontSize = 16.sp, lineHeight = 23.sp) },
    )
}
