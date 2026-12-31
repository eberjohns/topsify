import json
import os
import posixpath
import subprocess
import sys
from pathlib import Path

SOURCE_DIR = Path(r"C:\Users\eber_johns\Music")
TOOLS_DIR = Path(__file__).resolve().parent
CONFIG_FILE = TOOLS_DIR / ".sync_config.json"
STATE_FILE = TOOLS_DIR / ".sync_state.json"

ALLOWED_EXTENSIONS = {".mp3", ".flac", ".m4a", ".ogg", ".opus", ".wav", ".aac", ".lrc", ".jpg", ".jpeg", ".png", ".json", ".m3u"}
IGNORE_NAMES = {"desktop.ini", "thumbs.db", ".ds_store"}


def run_adb(args: list[str], check: bool = True) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["adb", *args],
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=check,
    )


def ensure_device_connected() -> None:
    res = run_adb(["devices"], check=False)
    lines = [ln.strip() for ln in res.stdout.splitlines()[1:] if ln.strip()]
    devices = [ln for ln in lines if ln.endswith("\tdevice") or " device" in ln]
    if not devices:
        print("ERROR: No phone detected via USB debugging.")
        print("Connect your phone by USB with USB debugging enabled and try again.")
        sys.exit(1)


def detect_phone_music_dir() -> str:
    if CONFIG_FILE.exists():
        saved = json.loads(CONFIG_FILE.read_text(encoding="utf-8")).get("phone_music_dir")
        if saved:
            check = run_adb(["shell", f'[ -d "{saved}" ] && echo OK'], check=False)
            if "OK" in check.stdout:
                return saved

    res = run_adb(
        ["shell", 'for d in /storage/*/Music/Downtify /sdcard/Music/Downtify; do [ -d "$d" ] && echo "$d"; done'],
        check=False,
    )
    candidates = [ln.strip() for ln in res.stdout.splitlines() if ln.strip().startswith("/")]
    # Prefer SD card (/storage/XXXX-XXXX/...) over /sdcard/...
    candidates.sort(key=lambda p: (0 if p.startswith("/storage/") and not p.startswith("/storage/emulated") else 1, p))

    if candidates:
        chosen = candidates[0]
        CONFIG_FILE.write_text(json.dumps({"phone_music_dir": chosen}, indent=2), encoding="utf-8")
        return chosen

    print("Could not auto-detect Music/Downtify on your phone.")
    chosen = input("Enter the full folder path on your phone (e.g. /storage/XXXX-XXXX/Music/Downtify): ").strip()
    if not chosen:
        sys.exit(1)
    CONFIG_FILE.write_text(json.dumps({"phone_music_dir": chosen}, indent=2), encoding="utf-8")
    return chosen


def get_remote_files(phone_dir: str) -> dict[str, int]:
    """Query existing files and sizes on the phone so we never re-push existing songs."""
    cmd = f'cd "{phone_dir}" && find . -type f -exec stat -c "%n|%s" {{}} +'
    res = run_adb(["shell", cmd], check=False)
    remote: dict[str, int] = {}
    if res.returncode != 0:
        return remote
    for line in res.stdout.splitlines():
        line = line.strip()
        if "|" not in line:
            continue
        rel, size_str = line.rsplit("|", 1)
        rel = rel.removeprefix("./")
        try:
            remote[rel] = int(size_str)
        except ValueError:
            pass
    return remote


def collect_local_files(source_dir: Path) -> dict[str, tuple[Path, int]]:
    local: dict[str, tuple[Path, int]] = {}
    if not source_dir.exists():
        print(f"ERROR: Source folder not found: {source_dir}")
        sys.exit(1)

    for root, _, files in os.walk(source_dir):
        for fname in files:
            if fname.lower() in IGNORE_NAMES:
                continue
            fpath = Path(root) / fname
            if fpath.suffix.lower() not in ALLOWED_EXTENSIONS:
                continue
            rel = fpath.relative_to(source_dir).as_posix()
            local[rel] = (fpath, fpath.stat().st_size)
    return local


def main() -> None:
    print("=== Topsify Music Sync ===")
    ensure_device_connected()
    phone_dir = detect_phone_music_dir()
    print(f"PC folder   : {SOURCE_DIR}")
    print(f"Phone folder: {phone_dir}")

    local_files = collect_local_files(SOURCE_DIR)

    if STATE_FILE.exists():
        known_state: dict[str, int] = json.loads(STATE_FILE.read_text(encoding="utf-8"))
    else:
        print("First sync: checking existing files on phone (so we only copy new ones)...")
        known_state = get_remote_files(phone_dir)
        print(f"Found {len(known_state)} existing files on phone.")

    to_push = [
        (rel, fpath, size)
        for rel, (fpath, size) in sorted(local_files.items())
        if known_state.get(rel) != size
    ]

    if not to_push:
        print("Everything is already up to date! No new files to copy.")
        STATE_FILE.write_text(
            json.dumps({rel: size for rel, (_, size) in local_files.items()}, indent=2),
            encoding="utf-8",
        )
        return

    print(f"\nFound {len(to_push)} new or updated file(s) to copy:")
    for idx, (rel, fpath, size) in enumerate(to_push, start=1):
        remote_path = posixpath.join(phone_dir, rel)
        remote_parent = posixpath.dirname(remote_path)
        print(f"[{idx}/{len(to_push)}] {rel}")
        run_adb(["shell", f'mkdir -p "{remote_parent}"'], check=False)
        res = run_adb(["push", str(fpath), remote_path], check=False)
        if res.returncode != 0:
            print(f"  FAILED: {res.stderr.strip() or res.stdout.strip()}")
        else:
            known_state[rel] = size

    STATE_FILE.write_text(json.dumps(known_state, indent=2), encoding="utf-8")

    print("\nTriggering Topsify rescan on phone...")
    run_adb(
        ["shell", "am", "start", "-n", "com.downtify.player/.ui.MainActivity", "-a", "com.downtify.player.ACTION_RESCAN"],
        check=False,
    )
    print("Done! Topsify is indexing the new songs.")


if __name__ == "__main__":
    main()
