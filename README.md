# Topsify

**Topsify** is a native, offline-first Android music player built in Kotlin & Jetpack Compose with Media3 (ExoPlayer) for playing a local Downtify-structured music library from an SD card or internal storage—with zero ads, zero analytics, and no internet permission.

**Copyright © 2026 eberjohns**

---

## Features
* **Direct SD Card Scanning:** Reads `<Artist>/<Album>/<Artists> - <Title>.mp3`, `.lrc`, `cover.jpg`, `Playlists/*.m3u`, and `.metadata/ArtistData/*.json` + `ArtistImage/*.jpg` directly via `MANAGE_EXTERNAL_STORAGE` (including hidden folders skipped by Android's MediaStore).
* **Spotify-Style Dark UI:** `#121212` dark surfaces, 6 selectable accent theme presets in Settings (**Green**, **Teal**, **Blue**, **Purple**, **Rose**, **Amber**), dynamic cover-tinted Full Player gradient, and automatic 2x2 album-art playlist collages.
* **Browse & Search:** Home (quick-access grid, Recently Played, Albums), live Search with Recent Searches, Library (Playlists, Songs with Title/Artist/Recently Added sorting, Albums, Artists with bio & related artists).
* **Playback & Audio Controls:** Media3 background `MediaSessionService`, lock screen & notification controls, Home Screen playback widget (resumes even when closed from Recents), Shuffle, Repeat (Off/All/One), Queue with Play Next / Add to Queue / smooth multi-track drag-to-reorder, Synced `.lrc` lyrics (tap any line to seek), Sleep Timer, Playback Speed (`0.5x`–`2.0x`), and 5-band Equalizer.
* **Collections, Stats & Backup:** Liked Songs, User Playlists (create, rename, delete, multi-select add, drag-to-reorder, M3U "Make a copy"), Listening Stats (tap **Topsify** on Home) with CSV export (`listening_history.csv`), and auto-backup (`DowntifyBackup/backup.json`) with one-tap Import.

---

## Download APK
Pre-built signed release APKs are available in [`releases/`](releases/README.md):
* [`releases/Topsify-v0.1.0.apk`](releases/Topsify-v0.1.0.apk)

---

## PC Download & Sync Helper (No Terminal Required)
Use the desktop GUI in [`tools/`](tools/README.md) to download new songs and incrementally sync only newly added files to your phone over USB:
1. *(Optional, for downloading)* Double-click `tools/setup_tools.bat` to install `spotdl`.
2. Double-click **`tools/Topsify Helper.vbs`** to open the GUI:
   * Choose your PC Music folder and Auto-Detect your phone's `Music/Downtify` folder.
   * Paste a link/song name and click **Download & Sync to Phone**, or click **Sync Only**.
   * Topsify automatically opens and indexes the newly copied songs.

---

## Build from Source
1. Open the project in **Android Studio** (or set `JAVA_HOME` to Android Studio's JBR and `ANDROID_HOME` to your Android SDK).
2. Run unit tests and build:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```
3. For signed release builds, create `keystore.properties` at the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) and run `.\gradlew.bat assembleRelease`.
