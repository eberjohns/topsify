# Manual steps (agent: walk the user through these when needed)
## Computer (Windows; music is at C:\Users\eber_johns\Music, seen from WSL as /mnt/c/...)
1. Install Android Studio and let it install the SDK. Build on Windows, not inside WSL.
2. Make hidden metadata readable, in WSL:
   `cd /mnt/c/Users/eber_johns/Music && sudo chmod -R a+rX .metadata`
3. Fill samples/ (see samples/README.md).

## Phone
4. Settings > About phone > tap "Build number" seven times, then enable USB debugging.
5. Connect by USB and accept the debugging prompt.

## SD card
6. Use it as portable storage, not internal (adoptable) storage. Formatting erases the card;
   exFAT suits 128 GB.
7. Copy the whole music folder, including .metadata and Playlists, to Music/Downtify on the card.
   A card reader is usually faster than USB.

## App
8. On first run, allow "All files access" and notifications, then pick Music/Downtify.
9. For battery-aggressive phones, set the app's battery use to Unrestricted.

## Release APK
10. The agent creates a signing key. Back up the key file and passwords outside the project; an
    update signed with a different key cannot install over the old app.
