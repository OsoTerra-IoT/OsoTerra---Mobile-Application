package com.osoterra.mobile.notifications

import com.osoterra.mobile.core.util.DataResult
import com.osoterra.mobile.domain.model.Alert
import com.osoterra.mobile.domain.model.AlertSeverity
import com.osoterra.mobile.domain.model.CorrectiveActionType
import com.osoterra.mobile.domain.model.NotificationPreferences
import com.osoterra.mobile.domain.repository.AlertRepository
import com.osoterra.mobile.domain.repository.NotificationPreferencesRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertNotificationCheckTest {

    private fun alert(id: String, severity: AlertSeverity = AlertSeverity.CRITICAL) =
        Alert(id, "p-$id", "Sector $id", severity, "", "", acknowledged = false)

    private class FakeAlerts(var result: DataResult<List<Alert>>) : AlertRepository {
        override suspend fun getAlerts() = result
        override suspend fun acknowledge(alertId: String): DataResult<Unit> = DataResult.Success(Unit)
        override suspend fun recordCorrectiveAction(alertId: String, type: CorrectiveActionType, notes: String): DataResult<Unit> =
            DataResult.Success(Unit)
    }

    private class FakePreferences(var result: DataResult<NotificationPreferences> = DataResult.Success(NotificationPreferences())) :
        NotificationPreferencesRepository {
        override suspend fun getPreferences() = result
        override suspend fun savePreferences(preferences: NotificationPreferences): DataResult<Unit> = DataResult.Success(Unit)
    }

    private class FakeStore : NotifiedAlertStore {
        val ids = mutableMapOf<String, Set<String>>()
        override suspend fun handled(userId: String) = ids[userId].orEmpty()
        override suspend fun save(userId: String, ids: Set<String>) { this.ids[userId] = ids }
        override suspend fun clear(userId: String) { ids.remove(userId) }
    }

    private class FakeNotifier(var allowed: Boolean = true) : AlertNotifier {
        val shown = mutableListOf<List<String>>()
        override fun canNotify() = allowed
        override fun show(alerts: List<Alert>) { shown += alerts.map { it.id } }
    }

    private val alerts = FakeAlerts(DataResult.Success(listOf(alert("1"), alert("2"))))
    private val prefs = FakePreferences()
    private val store = FakeStore()
    private val notifier = FakeNotifier()
    private var user: String? = "farmer"

    private val check = AlertNotificationCheck({ user }, alerts, prefs, store, notifier)

    @Test
    fun `new alerts are shown once and remembered for the user`() = runTest {
        assertEquals(CheckResult.Done(2), check.run())
        assertEquals(listOf(listOf("1", "2")), notifier.shown)
        assertEquals(setOf("1", "2"), store.ids["farmer"])

        assertEquals(CheckResult.Done(0), check.run())
        assertEquals(1, notifier.shown.size)
    }

    @Test
    fun `an advisor on the same phone gets the alerts of their own session`() = runTest {
        check.run()
        user = "advisor"
        assertEquals(CheckResult.Done(2), check.run())
        assertEquals(2, notifier.shown.size)
    }

    @Test
    fun `without connection the check asks to retry and the alert is notified later`() = runTest {
        alerts.result = DataResult.Error("Sin conexión")
        assertEquals(CheckResult.Retry("Sin conexión"), check.run())
        assertTrue(notifier.shown.isEmpty())
        assertTrue(store.ids.isEmpty())

        alerts.result = DataResult.Success(listOf(alert("1")))
        assertEquals(CheckResult.Done(1), check.run())
        assertEquals(listOf(listOf("1")), notifier.shown)
    }

    @Test
    fun `failing to read preferences also retries`() = runTest {
        prefs.result = DataResult.Error("timeout")
        assertEquals(CheckResult.Retry("timeout"), check.run())
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun `no session means nothing to check`() = runTest {
        user = null
        assertEquals(CheckResult.NoSession, check.run())
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun `when notifications are not allowed nothing is marked as notified`() = runTest {
        notifier.allowed = false
        assertEquals(CheckResult.NotAllowed, check.run())
        assertTrue(store.ids.isEmpty())

        notifier.allowed = true
        assertEquals(CheckResult.Done(2), check.run())
    }

    @Test
    fun `preferences filter what is shown`() = runTest {
        alerts.result = DataResult.Success(listOf(alert("w", AlertSeverity.WATCH), alert("c")))
        prefs.result = DataResult.Success(NotificationPreferences(minSeverity = AlertSeverity.CRITICAL))
        assertEquals(CheckResult.Done(1), check.run())
        assertEquals(listOf(listOf("c")), notifier.shown)
    }
}
