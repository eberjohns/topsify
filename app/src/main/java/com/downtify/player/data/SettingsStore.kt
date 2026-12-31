package com.downtify.player.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "downtify_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val MUSIC_FOLDER_PATH = stringPreferencesKey("music_folder_path")
        val LAST_SCAN_AT = longPreferencesKey("last_scan_at")
    }

    val musicFolderPath: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.MUSIC_FOLDER_PATH]
    }

    val lastScanAt: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_SCAN_AT]
    }

    suspend fun setMusicFolderPath(path: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MUSIC_FOLDER_PATH] = path
        }
    }

    suspend fun setLastScanAt(timestampMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SCAN_AT] = timestampMs
        }
    }
}
