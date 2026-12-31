package com.downtify.player.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "downtify_settings")

@Serializable
data class SavedPlaybackState(
    val queueSongIds: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val MUSIC_FOLDER_PATH = stringPreferencesKey("music_folder_path")
        val LAST_SCAN_AT = longPreferencesKey("last_scan_at")
        val SAVED_PLAYBACK = stringPreferencesKey("saved_playback")
    }

    private val json = Json { ignoreUnknownKeys = true }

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

    suspend fun savePlaybackState(state: SavedPlaybackState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SAVED_PLAYBACK] = json.encodeToString(state)
        }
    }

    suspend fun getSavedPlaybackState(): SavedPlaybackState? {
        val raw = context.dataStore.data.first()[Keys.SAVED_PLAYBACK] ?: return null
        return runCatching { json.decodeFromString<SavedPlaybackState>(raw) }.getOrNull()
    }
}
