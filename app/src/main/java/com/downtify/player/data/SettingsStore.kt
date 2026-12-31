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

@Serializable
enum class RecentSearchType {
    SONG,
    ARTIST,
    ALBUM
}

@Serializable
data class RecentSearchItem(
    val type: RecentSearchType,
    val id: String,
    val title: String,
    val subtitle: String,
    val coverPath: String? = null,
    val extra: String = ""
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val MUSIC_FOLDER_PATH = stringPreferencesKey("music_folder_path")
        val LAST_SCAN_AT = longPreferencesKey("last_scan_at")
        val SAVED_PLAYBACK = stringPreferencesKey("saved_playback")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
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

    val recentSearches: Flow<List<RecentSearchItem>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_SEARCHES] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<RecentSearchItem>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun addRecentSearch(item: RecentSearchItem) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]?.let {
                runCatching { json.decodeFromString<List<RecentSearchItem>>(it) }.getOrNull()
            }.orEmpty()
            val updated = (listOf(item) + current.filterNot { it.type == item.type && it.id == item.id }).take(20)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(updated)
        }
    }

    suspend fun removeRecentSearch(item: RecentSearchItem) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]?.let {
                runCatching { json.decodeFromString<List<RecentSearchItem>>(it) }.getOrNull()
            }.orEmpty()
            val updated = current.filterNot { it.type == item.type && it.id == item.id }
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(updated)
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }

    val accentPreset: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACCENT_PRESET]
    }

    suspend fun setAccentPreset(name: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCENT_PRESET] = name
        }
    }
}
