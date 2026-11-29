package com.osoterra.mobile.notifications

import com.osoterra.mobile.domain.model.Alert
import com.osoterra.mobile.domain.model.AlertSeverity
import com.osoterra.mobile.domain.model.NotificationPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertNotificationPlannerTest {

    private fun alert(id: String, severity: AlertSeverity = AlertSeverity.CRITICAL, acknowledged: Boolean = false) = Alert(
        id = id,
        plotId = "p-$id",
        plotName = "Sector $id",
        severity = severity,
        message = "",
        createdAt = "",
        acknowledged = acknowledged,
    )

    private val defaults = NotificationPreferences()

    @Test
    fun `new open alerts are notified`() {
        val plan = AlertNotificationPlanner.plan(listOf(alert("1"), alert("2")), emptySet(), defaults)
        assertEquals(listOf("1", "2"), plan.toNotify.map { it.id })
        assertEquals(setOf("1", "2"), plan.handledIds)
    }

    @Test
    fun `alerts already notified are not notified again`() {
        val plan = AlertNotificationPlanner.plan(listOf(alert("1"), alert("2")), setOf("1"), defaults)
        assertEquals(listOf("2"), plan.toNotify.map { it.id })
    }

    @Test
    fun `acknowledged alerts are not notified but are remembered`() {
        val plan = AlertNotificationPlanner.plan(listOf(alert("1", acknowledged = true)), emptySet(), defaults)
        assertTrue(plan.toNotify.isEmpty())
        assertEquals(setOf("1"), plan.handledIds)
    }

    @Test
    fun `alerts below the minimum level of the preferences are skipped`() {
        val prefs = NotificationPreferences(minSeverity = AlertSeverity.HIGH)
        val alerts = listOf(
            alert("w", AlertSeverity.WATCH),
            alert("h", AlertSeverity.HIGH),
            alert("c", AlertSeverity.CRITICAL),
        )
        val plan = AlertNotificationPlanner.plan(alerts, emptySet(), prefs)
        assertEquals(listOf("c", "h"), plan.toNotify.map { it.id })
        // La omitida también queda recordada: bajar el nivel después no avisa alertas viejas.
        assertEquals(setOf("w", "h", "c"), plan.handledIds)
    }

    @Test
    fun `nothing is notified when push notifications are turned off`() {
        val prefs = NotificationPreferences(pushEnabled = false, emailEnabled = true)
        val plan = AlertNotificationPlanner.plan(listOf(alert("1")), emptySet(), prefs)
        assertTrue(plan.toNotify.isEmpty())
        assertEquals(setOf("1"), plan.handledIds)
    }

    @Test
    fun `most severe alerts come first`() {
        val alerts = listOf(alert("w", AlertSeverity.WATCH), alert("c", AlertSeverity.CRITICAL), alert("h", AlertSeverity.HIGH))
        val plan = AlertNotificationPlanner.plan(alerts, emptySet(), defaults)
        assertEquals(listOf("c", "h", "w"), plan.toNotify.map { it.id })
    }

    @Test
    fun `resolved alerts are forgotten`() {
        val plan = AlertNotificationPlanner.plan(listOf(alert("2")), setOf("1", "2"), defaults)
        assertTrue(plan.toNotify.isEmpty())
        assertEquals(setOf("2"), plan.handledIds)
    }
}
