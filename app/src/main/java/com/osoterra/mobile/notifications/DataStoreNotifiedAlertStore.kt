package com.osoterra.mobile.notifications

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.notifiedAlerts by preferencesDataStore(name = "osoterra_notified_alerts")

/** Ids ya avisados por persona, en DataStore (como la sesión y las preferencias). */
class DataStoreNotifiedAlertStore(private val context: Context) : NotifiedAlertStore {

    private fun key(userId: String) = stringSetPreferencesKey("handled_$userId")

    override suspend fun handled(userId: String): Set<String> =
        context.notifiedAlerts.data.first()[key(userId)].orEmpty()

    override suspend fun save(userId: String, ids: Set<String>) {
        context.notifiedAlerts.edit { it[key(userId)] = ids }
    }

    override suspend fun clear(userId: String) {
        context.notifiedAlerts.edit { it.remove(key(userId)) }
    }
}
