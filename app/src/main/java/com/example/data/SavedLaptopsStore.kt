package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.savedLaptopsDataStore by preferencesDataStore(name = "saved_laptops_prefs")

class SavedLaptopsStore(private val context: Context) {

    private val savedIdsKey = stringSetPreferencesKey("saved_laptop_ids")
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")

    val savedLaptopIdsFlow: Flow<Set<String>> = context.savedLaptopsDataStore.data.map { prefs ->
        prefs[savedIdsKey] ?: emptySet()
    }

    val darkModeFlow: Flow<Boolean> = context.savedLaptopsDataStore.data.map { prefs ->
        prefs[darkModeKey] ?: false
    }

    suspend fun toggleSaved(laptopId: String) {
        context.savedLaptopsDataStore.edit { prefs ->
            val current = prefs[savedIdsKey] ?: emptySet()
            prefs[savedIdsKey] = if (laptopId in current) current - laptopId else current + laptopId
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.savedLaptopsDataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }
}
