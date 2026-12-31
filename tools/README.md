# Topsify PC Download & Sync Helper

This folder contains simple tools to download new songs on your PC and copy **only newly added/updated files** to your phone's `Music/Downtify` folder, then automatically trigger Topsify to index them.

## Setup (One Time)

1. **Phone connection:** Make sure your phone is connected via USB with **USB debugging** enabled (already done).
2. **Optional — `spotdl` for downloading new songs:**
   If you want `download_and_sync.bat` to download tracks directly from a link or song name in Topsify's folder format:
   ```powershell
   pip install spotdl
   ```
   *(If you already use `downtify` in WSL/Windows to download into `C:\Users\eber_johns\Music`, you don't need `spotdl`—just use `sync_music.bat`.)*

## Daily Usage (Simple!)

* **Just sync new songs you downloaded to `C:\Users\eber_johns\Music`:**
  Double-click **`tools\sync_music.bat`** (or run `.\tools\sync_music.bat` in terminal).
  - On the first run, it checks what is already on your phone so it **won't** re-copy your existing 283 songs.
  - On every run after that, it copies **only** the new `.mp3`, `.lrc`, `cover.jpg`, `.m3u`, and `.metadata` files and opens Topsify to **auto-rescan** them.

* **Download a new song + sync to phone in one step:**
  Double-click **`tools\download_and_sync.bat`**, paste a Spotify/YouTube link or song name, and press Enter.
