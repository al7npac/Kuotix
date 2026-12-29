package com.kuotix.app.core.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "kuotix_theme_prefs")

@Singleton
class ThemeStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.themeDataStore

    val settings: Flow<ThemeSettings> = dataStore.data.map { preferences ->
        ThemeSettings(
            mode = ThemeRules.parseMode(preferences[KEY_MODE]),
            palette = ThemeRules.parsePalette(preferences[KEY_PALETTE])
        )
    }

    suspend fun setMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[KEY_MODE] = mode.name
        }
    }

    suspend fun setPalette(palette: ThemePalette) {
        dataStore.edit { preferences ->
            preferences[KEY_PALETTE] = palette.name
        }
    }

    private companion object {
        val KEY_MODE = stringPreferencesKey("theme_mode")
        val KEY_PALETTE = stringPreferencesKey("theme_palette")
    }
}
