package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ismail_farm_prefs")

data class AppPreferences(
    val language: AppLanguage = AppLanguage.BENGALI,
    val maskBalances: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val lowFeedThresholdKg: Double = 25.0,
    val lastSyncedAt: Long? = null
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val MASK_BALANCES = booleanPreferencesKey("mask_balances")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val LOW_FEED_THRESHOLD_KG = doublePreferencesKey("low_feed_threshold_kg")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.BENGALI.code
        AppPreferences(
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.BENGALI,
            maskBalances = prefs[Keys.MASK_BALANCES] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            lowFeedThresholdKg = prefs[Keys.LOW_FEED_THRESHOLD_KG] ?: 25.0,
            lastSyncedAt = prefs[Keys.LAST_SYNCED_AT]
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setMaskBalances(mask: Boolean) {
        context.dataStore.edit { it[Keys.MASK_BALANCES] = mask }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setLowFeedThresholdKg(threshold: Double) {
        context.dataStore.edit { it[Keys.LOW_FEED_THRESHOLD_KG] = threshold.coerceAtLeast(1.0) }
    }

    suspend fun setLastSyncedAt(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNCED_AT] = millis }
    }
}
