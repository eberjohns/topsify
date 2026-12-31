# Topsify PC Download & Sync Helper

A simple desktop GUI (no terminal needed!) to download new songs on your PC and copy **only newly added/updated files** to your phone's `Music/Downtify` folder, then automatically trigger Topsify to index them.

## One-Time Setup
1. Connect your phone via USB with **USB debugging** enabled.
2. *(Optional, for downloading new songs)* Double-click **`setup_tools.bat`** (or click **Install / Update spotdl** inside the app).

## Daily Usage
* Double-click **`Topsify Helper.vbs`** to open the GUI window.
  * **PC Music Folder (Source):** Pick any music folder on your computer (`Browse...`).
  * **Phone Folder (Destination):** Click **Auto-Detect** (or enter your SD card path).
  * **Download & Sync to Phone:** Paste a Spotify/YouTube link or song name and click **Download & Sync to Phone**.
    * If a song fails to download or isn't found, the app logs the error, shows a warning, and does **not** push broken/partial files to your phone.
  * **Sync Only:** Copies only newly added/updated `.mp3`, `.lrc`, `cover.jpg`, `.m3u`, and `.metadata` files and opens Topsify to auto-rescan.

## Command-Line Usage (Optional)
```powershell
python tools\sync_music.py --source "C:\Users\you\Music" --dest "/storage/XXXX-XXXX/Music/Downtify"
```
