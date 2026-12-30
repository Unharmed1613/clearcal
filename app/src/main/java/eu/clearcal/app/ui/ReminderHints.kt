package eu.clearcal.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import eu.clearcal.app.R
import eu.clearcal.app.reminders.canNotify
import eu.clearcal.app.ui.theme.LocalClearColors

private const val GOOGLE_CALENDAR = "com.google.android.calendar"

/** Whether clearcal can remind, and how to ask for it. */
class NotificationAccess(val isAllowed: Boolean, val request: () -> Unit)

@Composable
fun rememberNotificationAccess(): NotificationAccess {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(canNotify(context)) }
    LifecycleResumeEffect(context) {
        allowed = canNotify(context)
        onPauseOrDispose {}
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = canNotify(context) }
    return NotificationAccess(allowed) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !allowed) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
fun NotificationsOffHint() {
    val context = LocalContext.current
    Hint(R.string.notifications_off, R.string.access_open_settings) { context.openNotificationSettings(context.packageName) }
}

@Composable
fun GoogleCalendarHint() {
    val context = LocalContext.current
    Hint(R.string.google_reminds_too, R.string.google_notifications) { context.openNotificationSettings(GOOGLE_CALENDAR) }
}

@Composable
fun rememberHasGoogleCalendar(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            context.packageManager.getApplicationInfo(GOOGLE_CALENDAR, 0).enabled
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}

@Composable
fun Hint(text: Int, button: Int? = null, onClick: () -> Unit = {}) {
    val colors = LocalClearColors.current
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(stringResource(text), Modifier.padding(horizontal = 16.dp), color = colors.body, fontSize = 14.sp, lineHeight = 20.sp)
        if (button != null) {
            TextButton(onClick, Modifier.padding(horizontal = 4.dp)) { Text(stringResource(button), color = colors.action, fontSize = 16.sp) }
        }
    }
}

private fun Context.openNotificationSettings(app: String) {
    try {
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, app))
    } catch (_: ActivityNotFoundException) {
        toast(R.string.no_app)
    }
}
