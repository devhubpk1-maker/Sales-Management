package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "dealheaven_prefs")

data class ThemePrefsState(
  val mode: ThemeMode = ThemeMode.SYSTEM,
  val accent: AccentTheme = AccentTheme.GOLD,
  val fingerprintEnabled: Boolean = true,
)

class ThemePreferencesRepository(private val context: Context) {
  private val modeKey = stringPreferencesKey("theme_mode")
  private val accentKey = stringPreferencesKey("accent_theme")
  private val fpKey = booleanPreferencesKey("fingerprint_enabled")

  val state: Flow<ThemePrefsState> =
    context.themeDataStore.data.map { prefs ->
      ThemePrefsState(
        mode = ThemeMode.fromKey(prefs[modeKey]),
        accent = AccentTheme.fromKey(prefs[accentKey]),
        fingerprintEnabled = prefs[fpKey] ?: true,
      )
    }

  suspend fun setMode(mode: ThemeMode) {
    context.themeDataStore.edit { it[modeKey] = mode.key }
  }

  suspend fun setAccent(accent: AccentTheme) {
    context.themeDataStore.edit { it[accentKey] = accent.key }
  }

  suspend fun setFingerprintEnabled(enabled: Boolean) {
    context.themeDataStore.edit { it[fpKey] = enabled }
  }
}
