package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AlertLimits
import com.example.domain.model.AppLanguage
import com.example.domain.model.DataSource
import com.example.domain.model.DemoScenario
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vitalsense_prefs"
)

data class AppPrefsState(
    val onboardingCompleted: Boolean = false,
    val guestSessionStarted: Boolean = false,
    val demoModeEnabled: Boolean = true,
    val demoPaused: Boolean = false,
    val demoScenario: DemoScenario = DemoScenario.NORMAL,
    val preferredDataSource: DataSource = DataSource.DEMO,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val disclaimerAccepted: Boolean = false,
    val alertLimits: AlertLimits = AlertLimits()
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GUEST_SESSION_STARTED = booleanPreferencesKey("guest_session_started")
        val DEMO_MODE_ENABLED = booleanPreferencesKey("demo_mode_enabled")
        val DEMO_PAUSED = booleanPreferencesKey("demo_paused")
        val DEMO_SCENARIO = stringPreferencesKey("demo_scenario")
        val PREFERRED_DATA_SOURCE = stringPreferencesKey("preferred_data_source")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")
        val ALERT_HR_LOW = intPreferencesKey("alert_hr_low")
        val ALERT_HR_HIGH = intPreferencesKey("alert_hr_high")
        val ALERT_BP_SYS = intPreferencesKey("alert_bp_sys")
        val ALERT_BP_DIA = intPreferencesKey("alert_bp_dia")
    }

    val prefsFlow: Flow<AppPrefsState> = context.dataStore.data.map { prefs ->
        AppPrefsState(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            guestSessionStarted = prefs[Keys.GUEST_SESSION_STARTED] ?: false,
            demoModeEnabled = prefs[Keys.DEMO_MODE_ENABLED] ?: true,
            demoPaused = prefs[Keys.DEMO_PAUSED] ?: false,
            demoScenario = prefs[Keys.DEMO_SCENARIO]
                ?.let { runCatching { DemoScenario.valueOf(it) }.getOrNull() }
                ?: DemoScenario.NORMAL,
            preferredDataSource = prefs[Keys.PREFERRED_DATA_SOURCE]
                ?.let { runCatching { DataSource.valueOf(it) }.getOrNull() }
                ?: DataSource.DEMO,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE]),
            disclaimerAccepted = prefs[Keys.DISCLAIMER_ACCEPTED] ?: false,
            alertLimits = AlertLimits(
                hrLow = prefs[Keys.ALERT_HR_LOW] ?: 50,
                hrHigh = prefs[Keys.ALERT_HR_HIGH] ?: 100,
                systolicHigh = prefs[Keys.ALERT_BP_SYS] ?: 140,
                diastolicHigh = prefs[Keys.ALERT_BP_DIA] ?: 90
            )
        )
    }

    suspend fun setOnboardingCompleted(acceptedDisclaimer: Boolean) {
        context.dataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = true
            it[Keys.DISCLAIMER_ACCEPTED] = acceptedDisclaimer
        }
    }

    suspend fun setGuestSessionStarted(started: Boolean) {
        context.dataStore.edit { it[Keys.GUEST_SESSION_STARTED] = started }
    }

    suspend fun setDemoModeEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.DEMO_MODE_ENABLED] = enabled
            if (enabled) {
                it[Keys.PREFERRED_DATA_SOURCE] = DataSource.DEMO.name
            } else if (it[Keys.PREFERRED_DATA_SOURCE] == DataSource.DEMO.name) {
                it[Keys.PREFERRED_DATA_SOURCE] = DataSource.MANUAL.name
            }
        }
    }

    suspend fun setPreferredDataSource(source: DataSource) {
        context.dataStore.edit {
            it[Keys.PREFERRED_DATA_SOURCE] = source.name
            it[Keys.DEMO_MODE_ENABLED] = (source == DataSource.DEMO)
        }
    }

    suspend fun setDemoPaused(paused: Boolean) {
        context.dataStore.edit { it[Keys.DEMO_PAUSED] = paused }
    }

    suspend fun setDemoScenario(scenario: DemoScenario) {
        context.dataStore.edit { it[Keys.DEMO_SCENARIO] = scenario.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE_CODE] = language.code }
    }

    suspend fun setAlertLimits(limits: AlertLimits) {
        context.dataStore.edit {
            it[Keys.ALERT_HR_LOW] = limits.hrLow.coerceIn(35, 70)
            it[Keys.ALERT_HR_HIGH] = limits.hrHigh.coerceIn(85, 180)
            it[Keys.ALERT_BP_SYS] = limits.systolicHigh.coerceIn(120, 200)
            it[Keys.ALERT_BP_DIA] = limits.diastolicHigh.coerceIn(75, 130)
        }
    }
}
