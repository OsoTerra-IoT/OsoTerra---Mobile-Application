package com.osoterra.mobile.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.osoterra.mobile.OsoTerraApp
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Revisa las alertas en segundo plano y avisa las nuevas (US32). Solo conecta
 * [AlertNotificationCheck] con el contenedor de la app; la lógica está allí.
 */
class AlertNotificationWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as OsoTerraApp).container
        val check = AlertNotificationCheck(
            currentUserId = { container.signedInUser()?.id },
            alerts = container.alertRepository,
            preferences = container.notificationPreferencesRepository,
            store = container.notifiedAlerts,
            notifier = SystemAlertNotifier(applicationContext),
        )
        return try {
            when (check.run()) {
                is CheckResult.Retry -> Result.retry()
                else -> Result.success()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

/** Programa las revisiones: cada 15 minutos (el mínimo de WorkManager) y una al entrar a la app. */
object AlertNotificationScheduler {
    private const val PERIODIC = "alert-notifications-periodic"
    private const val NOW = "alert-notifications-now"

    /** Solo corre con conexión: si el teléfono no tiene señal, WorkManager espera a que vuelva. */
    private val connected = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<AlertNotificationWorker>(15, TimeUnit.MINUTES)
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /**
     * Una revisión inmediata (al iniciar sesión, abrir la app o cargar un escenario de prueba).
     * El modo de prueba no usa la red, así que ahí no se exige conexión.
     */
    fun checkNow(context: Context, requireNetwork: Boolean = true) {
        val builder = OneTimeWorkRequestBuilder<AlertNotificationWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
        if (requireNetwork) builder.setConstraints(connected)
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, builder.build())
    }
}
