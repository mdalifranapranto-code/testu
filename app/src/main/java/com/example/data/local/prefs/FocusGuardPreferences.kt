package com.example.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.focusGuardDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "focus_guard_preferences"
)

data class GuardSettings(
    val hasAdminPin: Boolean = false,
    val defaultBreakMinutes: Int = 5,
    val emergencyDurationMinutes: Int = 5,
    val isProtectionEnabled: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilEpochMs: Long = 0L
)

class FocusGuardPreferences(private val context: Context) {

    private object Keys {
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val DEFAULT_BREAK_MINUTES = intPreferencesKey("default_break_minutes")
        val EMERGENCY_DURATION_MINUTES = intPreferencesKey("emergency_duration_minutes")
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val FAILED_PIN_ATTEMPTS = intPreferencesKey("failed_pin_attempts")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
    }

    val settingsFlow: Flow<GuardSettings> = context.focusGuardDataStore.data.map { prefs ->
        GuardSettings(
            hasAdminPin = !prefs[Keys.ADMIN_PIN_HASH].isNullOrBlank(),
            defaultBreakMinutes = (prefs[Keys.DEFAULT_BREAK_MINUTES] ?: 5).coerceIn(1, 60),
            emergencyDurationMinutes = (prefs[Keys.EMERGENCY_DURATION_MINUTES] ?: 5).coerceIn(1, 30),
            isProtectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: true,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            failedPinAttempts = prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0,
            pinLockoutUntilEpochMs = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L
        )
    }

    suspend fun getSettingsOnce(): GuardSettings = settingsFlow.first()

    suspend fun getAdminPinHash(): String? =
        context.focusGuardDataStore.data.map { it[Keys.ADMIN_PIN_HASH] }.first()

    suspend fun saveAdminPinHash(hash: String) {
        context.focusGuardDataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN_HASH] = hash
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun recordFailedPinAttempt(lockoutDurationMs: Long = 30_000L): Int {
        var newCount = 0
        context.focusGuardDataStore.edit { prefs ->
            val current = (prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0) + 1
            newCount = current
            prefs[Keys.FAILED_PIN_ATTEMPTS] = current
            if (current >= 5) {
                prefs[Keys.PIN_LOCKOUT_UNTIL] = System.currentTimeMillis() + lockoutDurationMs
            }
        }
        return newCount
    }

    suspend fun resetPinAttempts() {
        context.focusGuardDataStore.edit { prefs ->
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setDefaultBreakMinutes(minutes: Int) {
        context.focusGuardDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_BREAK_MINUTES] = minutes.coerceIn(1, 60)
        }
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        context.focusGuardDataStore.edit { prefs ->
            prefs[Keys.PROTECTION_ENABLED] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.focusGuardDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }
}
