# Playback
- Player lives in a MediaSessionService; UI talks to it through a MediaController.
- Foreground service type mediaPlayback; request notification permission on Android 13+.
- Handle audio focus, and pause when headphones are unplugged.
- Notification shows cover, title, artist, previous, play/pause, next, and like if practical.
- "Play next" inserts after the current song, including when shuffle is on.
- Turning shuffle off returns to the original order without restarting the song.
- A broken or missing file: show a message and skip. Stop if every song fails.
- SD card removed: stop cleanly, no crash.
- Save queue and position on pause, song change and periodically.
