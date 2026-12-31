# Progress
- Current milestone: M4 (ready to start)
- Phone model / Android version: POCO M2 Pro / Android 14
- Music folder path on SD card:
- Done: M1, M2 (283 songs, 5 M3U playlists), M3 (MediaSessionService + ExoPlayer, Coil cover art, song list, mini player, full player, notification/lock screen controls — verified on phone)
- Known issues: Full player title and next/previous icon visibility needs layout polish
- Decisions made: package `com.downtify.player`, AGP 9.5.3, Gradle 9.6.0, Kotlin 2.5.0, compileSdk 37.2, minSdk 26, targetSdk 36, no network permission, Room 2.8.5, KSP 2.3.16, DataStore 1.3.0, kotlinx-serialization-json 1.13.0, Media3 1.11.2, Coil 3.7.0
- Queued for post-core polish (M7+): Rename app to "Topsify", pick a custom accent color shade (replace Spotify green), fix full-player title/button visibility, add playback speed control & equalizer (inspired by Downtify repo)
