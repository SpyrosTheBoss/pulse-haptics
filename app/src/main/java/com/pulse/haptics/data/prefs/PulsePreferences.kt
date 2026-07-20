package com.pulse.haptics.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pulse_prefs")

/** Which color scheme to render, independent of (or following) the OS setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Small persisted settings: the chosen music folder, the user's haptic
 * intensity preference, and a per-install vibrator-latency calibration
 * offset (negative = fire the pulse earlier to compensate for actuator lag).
 */
class PulsePreferences(private val context: Context) {

    private object Keys {
        val FOLDER_URI = stringPreferencesKey("folder_uri")
        val HAPTIC_INTENSITY = floatPreferencesKey("haptic_intensity")
        val LATENCY_OFFSET_MS = intPreferencesKey("latency_offset_ms")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val folderUri: Flow<String?> = context.dataStore.data.map { it[Keys.FOLDER_URI] }

    val hapticIntensity: Flow<Float> =
        context.dataStore.data.map { it[Keys.HAPTIC_INTENSITY] ?: 0.8f }

    val latencyOffsetMs: Flow<Int> =
        context.dataStore.data.map { it[Keys.LATENCY_OFFSET_MS] ?: -60 }

    val onboardingCompleted: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.ONBOARDING_COMPLETED] ?: false }

    // Stored by name rather than ordinal so reordering the enum can't silently repoint an
    // existing install at a different mode. An unrecognized name falls back to SYSTEM.
    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM
    }

    suspend fun setFolderUri(uri: String) {
        context.dataStore.edit { it[Keys.FOLDER_URI] = uri }
    }

    suspend fun setHapticIntensity(value: Float) {
        context.dataStore.edit { it[Keys.HAPTIC_INTENSITY] = value.coerceIn(0f, 1f) }
    }

    suspend fun setLatencyOffsetMs(value: Int) {
        context.dataStore.edit { it[Keys.LATENCY_OFFSET_MS] = value }
    }

    suspend fun setOnboardingCompleted(value: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = value }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
