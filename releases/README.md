# Topsify — Releases

**Topsify** is a native, offline-first Android music player (Kotlin, Jetpack Compose, Media3/ExoPlayer) built for playing a Downtify-structured music library from an SD card or internal storage—with zero ads, zero analytics, and no internet permission.

**Copyright © 2026 eberjohns**

## Latest Release: `Topsify-v0.1.0.apk`

### Features
* **Direct SD Card Library:** Reads `<Artist>/<Album>/<Artists> - <Title>.mp3`, `.lrc`, `cover.jpg`, `Playlists/*.m3u`, and `.metadata/ArtistData/*.json` + `ArtistImage/*.jpg` directly via `MANAGE_EXTERNAL_STORAGE` (including hidden folders skipped by Android's media store).
* **Browse & Search:** Home (quick-access grid, Recently Played, Albums), Search (live results + Recent Searches), Library (Playlists with automatic 2x2 cover collages, Songs with Title/Artist/Recently Added sorting, Albums, Artists with bio & related artists).
* **Playback & Controls:** Media3 background `MediaSessionService`, lock screen & notification controls, Home Screen playback widget (resumes even when closed from Recents), Shuffle, Repeat (Off/All/One), Queue with Play Next / Add to Queue / drag-to-reorder, Synced `.lrc` lyrics (tap to seek), Sleep Timer, Playback Speed (`0.5x`–`2.0x`), and 5-band Equalizer.
* **Collections & Backup:** Liked Songs, User Playlists (create, rename, delete, multi-select add, drag-to-reorder, M3U "Make a copy"), auto-exporting `DowntifyBackup/backup.json` with one-tap Import.
* **Listening Stats & CSV Export:** Tap **Topsify** on Home to view total plays, time listened, Top Songs, Top Artists, and export `listening_history.csv`.
* **Theme Presets:** 6 selectable accent colors in Settings (**Green**, **Teal**, **Blue**, **Purple**, **Rose**, **Amber**).

### Installation
1. Copy `Topsify-v0.1.0.apk` to your Android phone (Android 8.0+ / API 26+).
2. Open the APK and allow **Install unknown apps** if prompted.
3. On first launch, grant **All files access** and **Notifications**, then pick your `Music/Downtify` folder.
