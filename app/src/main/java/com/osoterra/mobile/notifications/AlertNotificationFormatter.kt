package com.osoterra.mobile.notifications

import com.osoterra.mobile.domain.model.Alert
import com.osoterra.mobile.domain.model.AlertSeverity
import com.osoterra.mobile.ui.common.dsPerM
import kotlin.math.roundToInt

/** Textos de la notificación; en la app salen de `strings.xml` en el idioma elegido. */
interface AlertNotificationStrings {
    /** «En vigilancia», «Alto» o «Muy alto». */
    fun level(severity: AlertSeverity): String

    /** La recomendación de «Qué hacer» de la tarjeta de alerta. */
    fun recommendation(severity: AlertSeverity): String

    /** «Qué hacer:». */
    fun whatToDo(): String

    /** «ECe de 2.30 dS/m, 153 % del umbral del cultivo (1.5 dS/m).», como en la tarjeta. */
    fun reading(observed: String, percent: Int, threshold: String): String

    /** «Salinidad Muy alto en Sector Sur». */
    fun title(level: String, plotName: String): String

    /** «3 alertas de salinidad nuevas». */
    fun summaryTitle(count: Int): String

    /** Línea del resumen: «Muy alto · Sector Sur». */
    fun summaryLine(level: String, plotName: String): String
}

data class NotificationText(val title: String, val body: String)

data class SummaryText(val title: String, val lines: List<String>)

/** Arma el texto de la notificación con las mismas palabras que la tarjeta de alerta. */
class AlertNotificationFormatter(private val strings: AlertNotificationStrings) {

    fun single(alert: Alert): NotificationText {
        val level = strings.level(alert.severity)
        val action = "${strings.whatToDo()} ${strings.recommendation(alert.severity)}"
        val reading = readingOf(alert)
        return NotificationText(
            title = strings.title(level, alert.plotName),
            body = if (reading == null) action else "$reading $action",
        )
    }

    fun summary(alerts: List<Alert>): SummaryText = SummaryText(
        title = strings.summaryTitle(alerts.size),
        lines = alerts.map { strings.summaryLine(strings.level(it.severity), it.plotName) },
    )

    private fun readingOf(alert: Alert): String? {
        val observed = alert.observedDsPerM ?: return null
        val threshold = alert.thresholdDsPerM ?: return null
        if (threshold <= 0.0) return null
        return strings.reading(observed.dsPerM(), (observed / threshold * 100).roundToInt(), threshold.dsPerM(1))
    }
}
