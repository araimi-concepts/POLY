package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.polyDataStore by preferencesDataStore(name = "poly_settings")

class PreferencesRepository(context: Context) {
    private val store = context.applicationContext.polyDataStore

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val EXPORT_SAMPLE_RATE = intPreferencesKey("export_sample_rate")
        val HAS_COMPLETED_TUTORIAL = booleanPreferencesKey("has_completed_tutorial")
    }

    val darkThemeFlow: Flow<Boolean> = store.data.map { it[Keys.DARK_THEME] ?: false }
    val reducedMotionFlow: Flow<Boolean> = store.data.map { it[Keys.REDUCED_MOTION] ?: false }
    val exportSampleRateFlow: Flow<Int> = store.data.map { it[Keys.EXPORT_SAMPLE_RATE] ?: 44100 }
    val hasCompletedTutorialFlow: Flow<Boolean> = store.data.map { it[Keys.HAS_COMPLETED_TUTORIAL] ?: false }

    suspend fun isTutorialCompleted(): Boolean {
        return store.data.first()[Keys.HAS_COMPLETED_TUTORIAL] ?: false
    }

    suspend fun setTutorialCompleted(completed: Boolean) {
        store.edit { it[Keys.HAS_COMPLETED_TUTORIAL] = completed }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        store.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        store.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setExportSampleRate(rate: Int) {
        store.edit { it[Keys.EXPORT_SAMPLE_RATE] = rate }
    }
}
