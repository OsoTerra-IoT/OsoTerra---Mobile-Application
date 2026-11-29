package com.osoterra.mobile.notifications

import com.osoterra.mobile.domain.model.Alert
import com.osoterra.mobile.domain.model.NotificationPreferences

/**
 * Qué avisar en una revisión (US32).
 *
 * @property toNotify alertas nuevas que se muestran en el teléfono, de la más severa a la menos.
 * @property handledIds ids que quedan recordados para no volver a avisarlos: todas las alertas
 * abiertas de esta revisión (las que se avisan y las que se omiten por las preferencias). Las que
 * ya no llegan (resueltas) se olvidan, así la lista no crece sin límite.
 */
data class NotificationPlan(
    val toNotify: List<Alert>,
    val handledIds: Set<String>,
)

/** Decide qué alertas son nuevas y cuáles se avisan según las preferencias de la persona. */
object AlertNotificationPlanner {

    fun plan(
        openAlerts: List<Alert>,
        alreadyHandled: Set<String>,
        preferences: NotificationPreferences,
    ): NotificationPlan {
        val toNotify = if (!preferences.pushEnabled) {
            emptyList()
        } else {
            openAlerts
                .asSequence()
                .filter { !it.acknowledged }
                .filter { it.id !in alreadyHandled }
                .filter { it.severity.ordinal >= preferences.minSeverity.ordinal }
                .distinctBy { it.id }
                .sortedByDescending { it.severity.ordinal }
                .toList()
        }
        return NotificationPlan(
            toNotify = toNotify,
            handledIds = openAlerts.mapTo(mutableSetOf()) { it.id },
        )
    }
}
