package eu.clearcal.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearcal.app.R
import eu.clearcal.app.ui.theme.LocalClearColors

val CALENDAR_ACCESS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

/** Shown as long as clearcal may not read and write the calendars. */
@Composable
fun PermissionScreen(onResult: () -> Unit) {
    val colors = LocalClearColors.current
    val activity = LocalActivity.current
    // Android no longer asks after repeated refusals; then only the app settings help.
    var refusedForGood by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
        val granted = CALENDAR_ACCESS.all { answers[it] == true }
        refusedForGood = !granted && activity?.shouldShowRequestPermissionRationale(Manifest.permission.WRITE_CALENDAR) == false
        onResult()
    }
    Column(
        Modifier.fillMaxSize().background(colors.page).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.access_title), Modifier.semantics { heading() }, color = colors.heading,
            fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (refusedForGood) R.string.access_text_settings else R.string.access_text),
            color = colors.body, fontSize = 16.sp, lineHeight = 24.sp, textAlign = TextAlign.Center,
        )
        Button(
            onClick = {
                if (refusedForGood) {
                    activity?.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null))
                            // In a task of its own, so that opening clearcal again shows clearcal.
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                } else {
                    request.launch(CALENDAR_ACCESS)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.action, contentColor = colors.onAction),
        ) {
            Text(stringResource(if (refusedForGood) R.string.access_open_settings else R.string.access_allow), fontSize = 16.sp)
        }
    }
}
