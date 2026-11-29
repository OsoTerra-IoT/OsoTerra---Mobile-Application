package com.osoterra.mobile.notifications

import com.osoterra.mobile.core.util.DataResult
import com.osoterra.mobile.domain.model.Alert
import com.osoterra.mobile.domain.repository.AlertRepository
import com.osoterra.mobile.domain.repository.NotificationPreferencesRepository

/** Ids de alertas ya avisadas, por persona (productor y asesor pueden usar el mismo teléfono). */
interface NotifiedAlertStore {
    suspend fun handled(userId: String): Set<String>
    suspend fun save(userId: String, ids: Set<String>)
    suspend fun clear(userId: String)
}

/** Muestra las notificaciones del sistema. */
interface AlertNotifier {
    /** false si la persona no dio el permiso o apagó las notificaciones de la app. */
    fun canNotify(): Boolean
    fun show(alerts: List<Alert>)
}

sealed interface CheckResult {
    /** No hay sesión: no se revisa nada. */
    data object NoSession : CheckResult

    /** El teléfono no deja mostrar notificaciones; las alertas siguen en la pestaña Alertas. */
    data object NotAllowed : CheckResult

    /** Sin conexión o error del Backend: se reintenta más tarde (al volver la conexión). */
    data class Retry(val reason: String) : CheckResult

    data class Done(val notified: Int) : CheckResult
}

/**
 * Una revisión de alertas (US32): trae las alertas abiertas con el repositorio de siempre, aplica
 * las preferencias de notificación, avisa las nuevas y recuerda cuáles ya se avisaron. No sabe
 * nada de Android; el Worker solo la conecta.
 */
class AlertNotificationCheck(
    private val currentUserId: suspend () -> String?,
    private val alerts: AlertRepository,
    private val preferences: NotificationPreferencesRepository,
    private val store: NotifiedAlertStore,
    private val notifier: AlertNotifier,
) {

    suspend fun run(): CheckResult {
        val userId = currentUserId() ?: return CheckResult.NoSession
        // Sin permiso no se marca nada como avisado: si luego lo da, recibe las pendientes.
        if (!notifier.canNotify()) return CheckResult.NotAllowed
        val open = when (val result = alerts.getAlerts()) {
            is DataResult.Success -> result.data
            is DataResult.Error -> return CheckResult.Retry(result.message)
        }
        val prefs = when (val result = preferences.getPreferences()) {
            is DataResult.Success -> result.data
            is DataResult.Error -> return CheckResult.Retry(result.message)
        }
        val plan = AlertNotificationPlanner.plan(open, store.handled(userId), prefs)
        if (plan.toNotify.isNotEmpty()) notifier.show(plan.toNotify)
        store.save(userId, plan.handledIds)
        return CheckResult.Done(plan.toNotify.size)
    }
}
