package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.lowStockDataStore: DataStore<Preferences> by preferencesDataStore(name = "low_stock_prefs")

data class LowStockSettings(
    val notificationsEnabled: Boolean = true,
    val defaultLowStockThreshold: Double = 5.0,
    val lastNotifiedSignature: String = "",
    val dismissedBannerSignature: String = ""
)

class LowStockPreferences(context: Context) {
    private val dataStore = context.applicationContext.lowStockDataStore

    private object Keys {
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("low_stock_notifications_enabled")
        val DEFAULT_THRESHOLD = doublePreferencesKey("default_low_stock_threshold")
        val LAST_NOTIFIED_SIGNATURE = stringPreferencesKey("last_notified_signature")
        val DISMISSED_BANNER_SIGNATURE = stringPreferencesKey("dismissed_banner_signature")
    }

    val settingsFlow: Flow<LowStockSettings> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            LowStockSettings(
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                defaultLowStockThreshold = (prefs[Keys.DEFAULT_THRESHOLD] ?: 5.0).coerceAtLeast(0.0),
                lastNotifiedSignature = prefs[Keys.LAST_NOTIFIED_SIGNATURE] ?: "",
                dismissedBannerSignature = prefs[Keys.DISMISSED_BANNER_SIGNATURE] ?: ""
            )
        }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDefaultThreshold(threshold: Double) {
        dataStore.edit { it[Keys.DEFAULT_THRESHOLD] = threshold.coerceAtLeast(0.0) }
    }

    suspend fun setLastNotifiedSignature(signature: String) {
        dataStore.edit { it[Keys.LAST_NOTIFIED_SIGNATURE] = signature }
    }

    suspend fun setDismissedBannerSignature(signature: String) {
        dataStore.edit { it[Keys.DISMISSED_BANNER_SIGNATURE] = signature }
    }
}
