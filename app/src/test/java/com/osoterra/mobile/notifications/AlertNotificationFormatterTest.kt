package com.osoterra.mobile.notifications

import com.osoterra.mobile.domain.model.Alert
import com.osoterra.mobile.domain.model.AlertSeverity
import org.junit.Assert.assertEquals
import org.junit.Test

/** Mismas cadenas que `values/strings.xml`, para comprobar el texto final en español. */
private object SpanishStrings : AlertNotificationStrings {
    override fun level(severity: AlertSeverity) = when (severity) {
        AlertSeverity.WATCH -> "En vigilancia"
        AlertSeverity.HIGH -> "Alto"
        AlertSeverity.CRITICAL -> "Muy alto"
    }

    override fun recommendation(severity: AlertSeverity) = "acción ${severity.name.lowercase()}."
    override fun whatToDo() = "Qué hacer:"
    override fun reading(observed: String, percent: Int, threshold: String) =
        "ECe de $observed, $percent % del umbral del cultivo ($threshold)."
    override fun title(level: String, plotName: String) = "Salinidad $level en $plotName"
    override fun summaryTitle(count: Int) = "$count alertas de salinidad nuevas"
    override fun summaryLine(level: String, plotName: String) = "$level · $plotName"
}

class AlertNotificationFormatterTest {

    private val formatter = AlertNotificationFormatter(SpanishStrings)

    private fun alert(
        severity: AlertSeverity = AlertSeverity.CRITICAL,
        plot: String = "Sector El Algarrobo",
        observed: Double? = 2.3,
        threshold: Double? = 1.5,
    ) = Alert(
        id = "a1",
        plotId = "p1",
        plotName = plot,
        severity = severity,
        message = "",
        createdAt = "",
        acknowledged = false,
        observedDsPerM = observed,
        thresholdDsPerM = threshold,
    )

    @Test
    fun `single notification uses the wording of the alert card`() {
        val text = formatter.single(alert())
        assertEquals("Salinidad Muy alto en Sector El Algarrobo", text.title)
        assertEquals(
            "ECe de 2.30 dS/m, 153 % del umbral del cultivo (1.5 dS/m). Qué hacer: acción critical.",
            text.body,
        )
    }

    @Test
    fun `without a reading the body is only what to do`() {
        val text = formatter.single(alert(severity = AlertSeverity.WATCH, observed = null))
        assertEquals("Salinidad En vigilancia en Sector El Algarrobo", text.title)
        assertEquals("Qué hacer: acción watch.", text.body)
    }

    @Test
    fun `a zero threshold does not divide by zero`() {
        assertEquals("Qué hacer: acción high.", formatter.single(alert(severity = AlertSeverity.HIGH, threshold = 0.0)).body)
    }

    @Test
    fun `summary lists each plot with its level`() {
        val summary = formatter.summary(
            listOf(alert(plot = "Sector Sur"), alert(severity = AlertSeverity.HIGH, plot = "Sector Norte")),
        )
        assertEquals("2 alertas de salinidad nuevas", summary.title)
        assertEquals(listOf("Muy alto · Sector Sur", "Alto · Sector Norte"), summary.lines)
    }
}
