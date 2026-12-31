# Architecture
- Kotlin, Jetpack Compose, Material 3, Navigation Compose.
- Media3 (ExoPlayer + MediaSessionService) for playback.
- Room for the library index, likes, playlists, history; DataStore for settings.
- Coil for images; Coroutines and Flow; kotlinx.serialization for JSON.
- Single app module, packages: data/ (scan, parse, db), playback/, ui/ (one package per screen).
- Manual dependency injection is enough. minSdk 26 unless the phone calls for more.

## Data model
- Song(id = path relative to root, title, album, durationMs, sizeBytes, addedAt, lrcPath, coverPath)
- Artist, SongArtist(songId, artistName, position)
- Playlist(id, name, source = USER | M3U, coverPath), PlaylistEntry(playlistId, songId, position)
- Like(songId, likedAt); Play(songId, playedAt)

A rescan must never delete likes or playlist entries. Missing files are hidden, and return if the
file returns. Parsers are pure Kotlin with unit tests.
