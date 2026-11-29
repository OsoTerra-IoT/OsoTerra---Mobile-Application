package com.osoterra.mobile.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.osoterra.mobile.MainActivity
import com.osoterra.mobile.R
import com.osoterra.mobile.core.util.LocaleStore
import com.osoterra.mobile.domain.model.Alert
import com.osoterra.mobile.domain.model.AlertSeverity
import com.osoterra.mobile.ui.alerts.recommendation
import com.osoterra.mobile.ui.theme.Emerald700

/** Canal «Alertas de salinidad» y lo necesario para saber si se pueden mostrar avisos. */
object AlertNotifications {
    const val CHANNEL_ID = "salinity_alerts"
    internal const val GROUP_KEY = "com.osoterra.mobile.SALINITY_ALERTS"
    internal const val GROUP_SUMMARY_ID = 0

    /** Extra del Intent que abre la app en la pestaña Alertas. */
    const val EXTRA_OPEN_ALERTS = "com.osoterra.mobile.OPEN_ALERTS"

    /** Crea (o renombra al cambiar de idioma) el canal; en Android 7 no hay canales. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val localized = LocaleStore.wrap(context)
        val channel = NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.notif_channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = localized.getString(R.string.notif_channel_alerts_description) }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    /** true si hace falta pedir POST_NOTIFICATIONS (Android 13 o superior y aún no se dio). */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /** Permiso dado, notificaciones de la app encendidas y canal sin silenciar. */
    fun enabled(context: Context): Boolean {
        if (needsPermission(context)) return false
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = manager.getNotificationChannel(CHANNEL_ID)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    fun openAlertsIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_ALERTS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal fun notificationId(alert: Alert): Int =
        "alert:${alert.id}".hashCode().let { if (it == GROUP_SUMMARY_ID) 1 else it }
}

/** Textos de `strings.xml` en el idioma elegido en la app (no el del teléfono). */
class ResourceNotificationStrings(context: Context) : AlertNotificationStrings {
    private val localized = LocaleStore.wrap(context)

    override fun level(severity: AlertSeverity): String = localized.getString(
        when (severity) {
            AlertSeverity.WATCH -> R.string.salinity_watch
            AlertSeverity.HIGH -> R.string.salinity_high
            AlertSeverity.CRITICAL -> R.string.salinity_critical
        },
    )

    override fun recommendation(severity: AlertSeverity): String = localized.getString(severity.recommendation())
    override fun whatToDo(): String = localized.getString(R.string.alerts_what_to_do)
    override fun reading(observed: String, percent: Int, threshold: String): String =
        localized.getString(R.string.alerts_message, observed, percent, threshold)
    override fun title(level: String, plotName: String): String = localized.getString(R.string.notif_alert_title, level, plotName)
    override fun summaryTitle(count: Int): String =
        localized.resources.getQuantityString(R.plurals.notif_alerts_summary_title, count, count)
    override fun summaryLine(level: String, plotName: String): String =
        localized.getString(R.string.notif_alert_summary_line, level, plotName)
}

/**
 * Publica una notificación por alerta nueva en el canal «Alertas de salinidad»; si son varias,
 * las agrupa bajo un resumen. Tocar cualquiera abre la app en la pestaña Alertas.
 */
class SystemAlertNotifier(private val context: Context) : AlertNotifier {

    override fun canNotify(): Boolean = AlertNotifications.enabled(context)

    override fun show(alerts: List<Alert>) {
        if (alerts.isEmpty()) return
        // Android 13+: sin el permiso no se publica nada (la alerta queda en la pestaña Alertas).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        AlertNotifications.createChannel(context)
        val formatter = AlertNotificationFormatter(ResourceNotificationStrings(context))
        val manager = NotificationManagerCompat.from(context)
        val open = AlertNotifications.openAlertsIntent(context)
        val grouped = alerts.size > 1
        alerts.forEach { alert ->
            val text = formatter.single(alert)
            val builder = base(open)
                .setContentTitle(text.title)
                .setContentText(text.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            if (grouped) builder.setGroup(AlertNotifications.GROUP_KEY)
            manager.notify(AlertNotifications.notificationId(alert), builder.build())
        }
        if (grouped) {
            val summary = formatter.summary(alerts)
            val inbox = NotificationCompat.InboxStyle().setBigContentTitle(summary.title)
            summary.lines.forEach(inbox::addLine)
            val builder = base(open)
                .setContentTitle(summary.title)
                .setContentText(summary.lines.joinToString(", "))
                .setStyle(inbox)
                .setGroup(AlertNotifications.GROUP_KEY)
                .setGroupSummary(true)
            manager.notify(AlertNotifications.GROUP_SUMMARY_ID, builder.build())
        }
    }

    private fun base(open: PendingIntent) = NotificationCompat.Builder(context, AlertNotifications.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_salinity_alert)
        .setColor(Emerald700.toArgb())
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setContentIntent(open)
        .setAutoCancel(true)
}
