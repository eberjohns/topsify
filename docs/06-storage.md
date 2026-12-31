# Storage
- Music lives on a 128 GB SD card (internal storage is 64 GB). Path looks like
  /storage/XXXX-XXXX/Music/Downtify. Never hard-code the ID.
- Permission: MANAGE_EXTERNAL_STORAGE ("All files access") on Android 11+, because .lrc, .m3u and
  .json are not media files. READ_EXTERNAL_STORAGE below that. Fine for a sideloaded app.
- Folder picker: list volumes with StorageManager and browse folders in-app, so real file paths are
  available. Below Android 11, find volumes with getExternalFilesDirs.
- The system media index skips hidden folders, so read the files directly.
- Scan off the main thread. Skip unchanged files (size + modified time). App opens from the cached
  index, without rescanning.
- If the card is missing, keep all data and show "SD card not available" with a retry.
- Likes, playlists and history are in the app database.
- Backup (C5): write `<SD card>/DowntifyBackup/backup.json` after changes and on "Export".
  Import asks before replacing anything. Store song paths relative to the music folder.
