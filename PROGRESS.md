# Progress
- Current milestone: M6 (awaiting phone test) -> M7 next
- Phone model / Android version: POCO M2 Pro / Android 14
- Music folder path on SD card:
- Done: M1, M2 (283 songs, 5 M3U playlists), M3 (playback service, mini/full player — verified on phone), M4 (Home, Search, Library, Album/Artist/Playlist pages, Settings — verified on phone), M5 (Likes/Liked Songs, user playlist CRUD, multi-select add, drag reorder, M3U Make a copy — verified on phone), M6 (Synced .lrc lyrics, Queue sheet + Play Next/Add to Queue + drag reorder, Shuffle/Repeat, Sleep Timer, Restore last song/position/queue on restart)
- Known issues:
- Decisions made: package `com.downtify.player`, AGP 9.5.3, Gradle 9.6.0, Kotlin 2.5.0, compileSdk 37.2, minSdk 26, targetSdk 36, no network permission, Room 2.8.5, KSP 2.3.16, DataStore 1.3.0, kotlinx-serialization-json 1.13.0, Media3 1.11.2, Coil 3.7.0
- Queued for post-core polish (M7+): Rename app to "Topsify", pick a custom accent color shade (replace Spotify green), fix full-player title/button visibility, add playback speed control & equalizer (inspired by Downtify repo)
