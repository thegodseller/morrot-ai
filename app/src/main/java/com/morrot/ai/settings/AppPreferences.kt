package com.morrot.ai.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.morrot.ai.obd.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "morrot_settings")

enum class AppLanguage(val code: String, val label: String) {
    THAI("th", "ไทย (ค่าเริ่มต้น)"),
    ENGLISH("en", "English")
}

data class UserSettings(
    val language: AppLanguage = AppLanguage.THAI,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val pollingIntervalMs: Long = 450L,
    val aiCloudConsentGranted: Boolean = false,
    val retentionDays: Int = 30
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val POLLING_MS = intPreferencesKey("polling_ms")
        val AI_CONSENT = booleanPreferencesKey("ai_cloud_consent")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            language = if (prefs[Keys.LANGUAGE] == "en") AppLanguage.ENGLISH else AppLanguage.THAI,
            unitSystem = if (prefs[Keys.UNIT_SYSTEM] == "IMPERIAL") UnitSystem.IMPERIAL else UnitSystem.METRIC,
            pollingIntervalMs = (prefs[Keys.POLLING_MS] ?: 450).toLong(),
            aiCloudConsentGranted = prefs[Keys.AI_CONSENT] ?: false,
            retentionDays = prefs[Keys.RETENTION_DAYS] ?: 30
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        context.dataStore.edit { it[Keys.UNIT_SYSTEM] = unitSystem.name }
    }

    suspend fun setAiConsent(granted: Boolean) {
        context.dataStore.edit { it[Keys.AI_CONSENT] = granted }
    }
}
