package com.osoterra.mobile

import android.app.Application
import com.osoterra.mobile.di.AppContainer
import com.osoterra.mobile.notifications.AlertNotificationScheduler
import com.osoterra.mobile.notifications.AlertNotifications

class OsoTerraApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Notificaciones de alertas (US32): canal y revisión periódica en segundo plano.
        AlertNotifications.createChannel(this)
        AlertNotificationScheduler.schedulePeriodic(this)
    }
}
