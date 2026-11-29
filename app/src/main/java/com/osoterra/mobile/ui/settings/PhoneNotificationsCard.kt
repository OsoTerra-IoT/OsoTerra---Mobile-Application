package com.osoterra.mobile.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.osoterra.mobile.R
import com.osoterra.mobile.notifications.AlertNotificationScheduler
import com.osoterra.mobile.notifications.AlertNotifications
import com.osoterra.mobile.ui.common.SerenaCard
import com.osoterra.mobile.ui.common.SoftIcon
import com.osoterra.mobile.ui.theme.Emerald700
import com.osoterra.mobile.ui.theme.OliveLine
import com.osoterra.mobile.ui.theme.SageInk

/**
 * Estado de los avisos en el teléfono (US32). Si están apagados, ofrece pedir el permiso
 * (Android 13+) o abrir los ajustes de notificaciones de la app; se vuelve a leer al regresar.
 */
@Composable
fun PhoneNotificationsCard(requireNetwork: Boolean) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AlertNotifications.enabled(context)) }
    // Tras una negativa, el sistema puede no volver a mostrar el diálogo: se ofrece ir a ajustes.
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = AlertNotifications.enabled(context)
        denied = !granted
        if (granted) AlertNotificationScheduler.checkNow(context, requireNetwork)
    }
    LifecycleResumeEffect(Unit) {
        val now = AlertNotifications.enabled(context)
        if (now && !enabled) AlertNotificationScheduler.checkNow(context, requireNetwork)
        enabled = now
        onPauseOrDispose { }
    }

    SerenaCard(padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SoftIcon(if (enabled) Icons.Outlined.PhoneAndroid else Icons.Outlined.NotificationsOff, size = 36.dp)
            Text(
                stringResource(R.string.notif_phone_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .semantics { heading() },
            )
        }
        Text(
            stringResource(if (enabled) R.string.notif_phone_on else R.string.notif_phone_off),
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) SageInk else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(top = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (!enabled) {
            val askPermission = !denied && AlertNotifications.needsPermission(context)
            OutlinedButton(
                onClick = {
                    if (askPermission) {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openNotificationSettings(context)
                    }
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OliveLine),
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(if (askPermission) R.string.notif_phone_allow else R.string.notif_phone_settings),
                    color = Emerald700,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
