package dev.edgardeleonortega.teloanoto.ui.editor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** What Android needs for a notice to show up on time. */
class ReminderPermissions(val notificationsOn: Boolean, val exact: Boolean, private val ask: () -> Unit) {
    fun askIfNeeded() {
        if (!notificationsOn) ask()
    }
}

@Composable
fun rememberReminderPermissions(): ReminderPermissions {
    val context = LocalContext.current
    val scheduler = remember { (context.applicationContext as TeLoAnotoApp).container.reminders }
    var notificationsOn by remember { mutableStateOf(true) }
    var exact by remember { mutableStateOf(true) }
    fun refresh() {
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        exact = scheduler.canBeExact
    }
    // Also after coming back from Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    return ReminderPermissions(notificationsOn, exact) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Tapping it opens the right setting. Shows nothing if all is well. */
@Composable
fun PermissionWarning(permissions: ReminderPermissions, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (!permissions.notificationsOn) {
        Warning(stringResource(R.string.reminder_notifications_off), modifier) { openNotificationSettings(context) }
    } else if (!permissions.exact) {
        Warning(stringResource(R.string.reminder_inexact), modifier) { openExactAlarmSettings(context) }
    }
}

@Composable
private fun Warning(text: String, modifier: Modifier, onClick: () -> Unit) {
    PixelCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(PixelIcons.Error, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun openNotificationSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    context.startActivity(
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)),
    )
}
