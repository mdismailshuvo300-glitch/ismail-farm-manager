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
    val loggedInUserId: Long? = null,
    val language: AppLanguage = AppLanguage.BENGALI,
    val maskBalances: Boolean = false,
    val requireLoginOnLaunch: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val lowFeedThresholdKg: Double = 25.0,
    val lastLocalSnapshotAt: Long? = null
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val LOGGED_IN_USER_ID = longPreferencesKey("logged_in_user_id")
        val LANGUAGE = stringPreferencesKey("language")
        val MASK_BALANCES = booleanPreferencesKey("mask_balances")
        val REQUIRE_LOGIN_ON_LAUNCH = booleanPreferencesKey("require_login_on_launch")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val LOW_FEED_THRESHOLD_KG = doublePreferencesKey("low_feed_threshold_kg")
        val LAST_LOCAL_SNAPSHOT_AT = longPreferencesKey("last_local_snapshot_at")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val uid = prefs[Keys.LOGGED_IN_USER_ID]?.takeIf { it > 0L }
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.BENGALI.code
        AppPreferences(
            loggedInUserId = uid,
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.BENGALI,
            maskBalances = prefs[Keys.MASK_BALANCES] ?: false,
            requireLoginOnLaunch = prefs[Keys.REQUIRE_LOGIN_ON_LAUNCH] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            lowFeedThresholdKg = prefs[Keys.LOW_FEED_THRESHOLD_KG] ?: 25.0,
            lastLocalSnapshotAt = prefs[Keys.LAST_LOCAL_SNAPSHOT_AT]
        )
    }

    suspend fun setLoggedInUserId(userId: Long?) {
        context.dataStore.edit { prefs ->
            if (userId != null && userId > 0L) {
                prefs[Keys.LOGGED_IN_USER_ID] = userId
            } else {
                prefs.remove(Keys.LOGGED_IN_USER_ID)
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setMaskBalances(mask: Boolean) {
        context.dataStore.edit { it[Keys.MASK_BALANCES] = mask }
    }

    suspend fun setRequireLoginOnLaunch(required: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_LOGIN_ON_LAUNCH] = required }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setLowFeedThresholdKg(threshold: Double) {
        context.dataStore.edit { it[Keys.LOW_FEED_THRESHOLD_KG] = threshold.coerceAtLeast(1.0) }
    }

    suspend fun setLastLocalSnapshotAt(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_LOCAL_SNAPSHOT_AT] = millis }
    }
}
