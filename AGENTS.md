# Downtify Player: agent instructions

Native Android app (Kotlin) that plays a Downtify music folder stored on the phone's SD card,
with a Spotify-style interface. Personal use, sideloaded. Not for Google Play.

## Where to look (open only what the current task needs)
| File | Contents |
|---|---|
| docs/01-requirements.md | Features, with IDs |
| docs/02-data-format.md | Downtify folder layout and parsing rules |
| docs/03-architecture.md | Stack, modules, data model |
| docs/04-ui.md | Screens and interactions |
| docs/05-playback.md | Player, queue, shuffle, notification |
| docs/06-storage.md | SD card, permissions, scanning, saved data |
| docs/07-milestones.md | Build order and "done" checks |
| docs/08-testing.md | Tests and device checklist |
| docs/09-manual-steps.md | What the human must do |
| PROGRESS.md | Current state. Read first, update last |
| samples/ | Real files from the user's library |

## Rules
1. Read PROGRESS.md, then the current milestone. Do one milestone at a time.
2. A milestone is done only when it builds, tests pass and its checks are met. Then stop, report,
   and wait for the user.
3. The user is not an Android developer. When a manual step is needed, stop and give numbered steps,
   one action each, with the exact command or menu path and what they should see.
4. Never write, rename or delete anything in the music folder. The only exception is the backup
   folder in docs/06-storage.md.
5. No network permission, analytics, accounts or ads.
6. Use current stable library versions. Look them up; do not rely on memory.
7. If samples/ contradicts a doc, trust the sample, update the doc and tell the user.
8. If a requirement is unclear, ask. Do not invent features.
9. Commit with git after each milestone.
