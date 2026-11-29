package com.osoterra.mobile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osoterra.mobile.core.util.LocaleStore
import com.osoterra.mobile.notifications.AlertNotifications
import com.osoterra.mobile.ui.navigation.OsoTerraRoot
import com.osoterra.mobile.ui.theme.OsoTerraTheme

class MainActivity : ComponentActivity() {
    /** true si la app se abrió desde una notificación de alerta: se va a la pestaña Alertas. */
    private var openAlerts by mutableStateOf(false)

    /** Español por defecto; inglés si la persona lo eligió en el Perfil. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleStore.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openAlerts = intent.opensAlerts()
        setContent {
            OsoTerraTheme {
                OsoTerraRoot(
                    openAlertsRequested = openAlerts,
                    onOpenAlertsHandled = { openAlerts = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.opensAlerts()) openAlerts = true
    }

    private fun Intent?.opensAlerts() = this?.getBooleanExtra(AlertNotifications.EXTRA_OPEN_ALERTS, false) == true
}
