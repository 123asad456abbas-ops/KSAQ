package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kaqDataStore by preferencesDataStore(name = "kaq_preferences")

class ThemePreferencesRepository(private val context: Context) {
  private val themeKey = stringPreferencesKey("theme_preference")

  val themePreference: Flow<ThemePreference> =
    context.kaqDataStore.data.map { prefs ->
      val raw = prefs[themeKey]
      ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

  suspend fun setThemePreference(preference: ThemePreference) {
    context.kaqDataStore.edit { prefs -> prefs[themeKey] = preference.name }
  }
}
