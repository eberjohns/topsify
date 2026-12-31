# Downtify folder format
```
<root>/
  <Artist>/<Album>/<Artists> - <Title>.mp3
                   <same name>.lrc        (optional)
                   cover.jpg
  Playlists/<Name>.m3u  and  <Name>.jpg
  .metadata/ArtistData/<Artist>.json      (hidden folder)
  desktop.ini                             (ignore)
```
## Song information, in order of preference
1. Embedded tags (title, artist, album, track number, duration). In samples/, `TPE1` separates
   multiple artists with `"; "` (and `TXXX:ARTISTS` stores null-separated names).
2. File and folder names.

## Name parsing
- Artists are separated by ", ". Title follows " - ".
- The top folder name may itself contain " - " ("Vivek - Mervin"). If the file name starts with the
  folder name, search for the separator only after it.
- Titles may contain " - ": "A, B - Arabic Kuthu - Halamithi Habibo (From Beast)".
- Album is the parent folder; primary artist is the top folder.

## Real cases to handle
- Non-ASCII names: en dash (Salim–Sulaiman), curly quotes, ō, ž, é.
- Very long file names with many artists.
- Album folders that are empty.
- Songs without .lrc; folders with several songs sharing one cover.jpg.
- The same song in two folders (e.g. "Avatharam" and "Avatharam (Original Motion Picture
  Soundtrack)"). Hide a duplicate only if name and size match, and keep playlists pointing to it.
- Missing cover: show a placeholder.

## .lrc
Lines like `[mm:ss.xx] text`; several stamps per line are possible; honour `[offset:ms]`
(positive shows lyrics earlier). Ignore [ar:] style tags. No stamps: show as plain text.

## .m3u
Entries in samples/ use `#EXTM3U`, `#EXTINF:<seconds>,<artists> - <title>`, and relative
forward-slash paths from `Playlists/` (e.g. `../<Artist>/<Album>/<File>.mp3`). Match entries by
longest path suffix, then file name. Ignore # lines. Use UTF-8 and tolerate bad bytes.

## Artist JSON
Fields used: name, bio, genre, related_artists. Missing file or field is normal.
`current_cover` is a remote path fragment, not a local image: ignore it. Local artist images
live at `.metadata/ArtistImage/<Artist>.jpg`; if none, use a cover from one of the artist's songs.
