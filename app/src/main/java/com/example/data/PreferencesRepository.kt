package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.relyxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "relyx_preferences"
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage(val code: String) {
    DE("DE"),
    EN("EN")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.DE
)

class PreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val languageKey = stringPreferencesKey("app_language")

    val preferencesFlow: Flow<UserPreferences> = context.applicationContext.relyxDataStore.data.map { prefs ->
        val rawTheme = prefs[themeKey]
        val theme = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.SYSTEM
        val rawLang = prefs[languageKey]
        val language = AppLanguage.entries.firstOrNull { it.name == rawLang } ?: AppLanguage.DE
        UserPreferences(themeMode = theme, language = language)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.relyxDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.applicationContext.relyxDataStore.edit { prefs ->
            prefs[languageKey] = language.name
        }
    }
}
