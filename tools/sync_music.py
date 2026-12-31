import argparse
import json
import os
import posixpath
import subprocess
import sys
from pathlib import Path
from typing import Callable

DEFAULT_SOURCE_DIR = Path.home() / "Music"
TOOLS_DIR = Path(__file__).resolve().parent
CONFIG_FILE = TOOLS_DIR / ".sync_config.json"
STATE_FILE = TOOLS_DIR / ".sync_state.json"

ALLOWED_EXTENSIONS = {
    ".mp3", ".flac", ".m4a", ".ogg", ".opus", ".wav", ".aac",
    ".lrc", ".jpg", ".jpeg", ".png", ".json", ".m3u",
}
IGNORE_NAMES = {"desktop.ini", "thumbs.db", ".ds_store"}


def run_adb(args: list[str], check: bool = True) -> subprocess.CompletedProcess[str]:
    startupinfo = None
    if os.name == "nt":
        startupinfo = subprocess.STARTUPINFO()
        startupinfo.dwFlags |= subprocess.STARTF_USESHOWWINDOW
    return subprocess.run(
        ["adb", *args],
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=check,
        startupinfo=startupinfo,
    )


def load_config() -> dict:
    if CONFIG_FILE.exists():
        try:
            return json.loads(CONFIG_FILE.read_text(encoding="utf-8"))
        except Exception:
            return {}
    return {}


def save_config(cfg: dict) -> None:
    CONFIG_FILE.write_text(json.dumps(cfg, indent=2), encoding="utf-8")


def is_device_connected() -> bool:
    try:
        res = run_adb(["devices"], check=False)
    except FileNotFoundError:
        return False
    lines = [ln.strip() for ln in res.stdout.splitlines()[1:] if ln.strip()]
    return any(ln.endswith("\tdevice") or " device" in ln for ln in lines)


def list_storage_roots() -> list[tuple[str, str]]:
    """Return [(friendly_label, android_path), ...] for readable storage roots."""
    roots: list[tuple[str, str]] = []
    res = run_adb(["shell", "ls -1 /storage 2>/dev/null"], check=False)
    for name in res.stdout.splitlines():
        name = name.strip().rstrip("/")
        if not name or name in {"emulated", "self"}:
            continue
        roots.append((f"SD Card ({name})", f"/storage/{name}"))
    roots.append(("Internal Storage", "/sdcard"))
    return roots


def detect_phone_music_dir() -> str | None:
    res = run_adb(
        [
            "shell",
            'for d in /storage/*/Music/Downtify /storage/*/Music/my_music /storage/*/Music/* /sdcard/Music/Downtify /sdcard/Music/*; '
            'do [ -d "$d" ] && echo "$d"; done',
        ],
        check=False,
    )
    candidates = [ln.strip() for ln in res.stdout.splitlines() if ln.strip().startswith("/")]
    # Ignore system/hidden Music subfolders like .thumbnails
    candidates = [c for c in candidates if not posixpath.basename(c).startswith(".")]
    candidates.sort(
        key=lambda p: (
            0 if p.startswith("/storage/") and not p.startswith("/storage/emulated") else 1,
            0 if p.endswith(("/Downtify", "/my_music")) else 1,
            p,
        )
    )
    return candidates[0] if candidates else None


def get_remote_files(phone_dir: str) -> dict[str, int]:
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


def sync_library(
    source_dir: Path,
    phone_dir: str,
    log: Callable[[str], None] = print,
) -> tuple[int, int]:
    """Returns (pushed_count, failed_count)."""
    if not is_device_connected():
        raise RuntimeError("No phone detected via USB debugging. Connect your phone and enable USB debugging.")
    if not source_dir.exists():
        raise RuntimeError(f"Source folder not found: {source_dir}")
    if not phone_dir.strip():
        raise RuntimeError("Phone destination folder is empty.")

    cfg = load_config()
    cfg["source_dir"] = str(source_dir)
    cfg["phone_music_dir"] = phone_dir
    save_config(cfg)

    log(f"PC folder   : {source_dir}")
    log(f"Phone folder: {phone_dir}")

    local_files = collect_local_files(source_dir)

    if STATE_FILE.exists():
        known_state: dict[str, int] = json.loads(STATE_FILE.read_text(encoding="utf-8"))
    else:
        log("First sync: checking existing files on phone...")
        known_state = get_remote_files(phone_dir)
        log(f"Found {len(known_state)} existing files on phone.")

    to_push = [
        (rel, fpath, size)
        for rel, (fpath, size) in sorted(local_files.items())
        if known_state.get(rel) != size
    ]

    if not to_push:
        log("Everything is already up to date! No new files to copy.")
        STATE_FILE.write_text(
            json.dumps({rel: size for rel, (_, size) in local_files.items()}, indent=2),
            encoding="utf-8",
        )
        return (0, 0)

    log(f"Copying {len(to_push)} new or updated file(s)...")
    pushed = 0
    failed = 0
    for idx, (rel, fpath, size) in enumerate(to_push, start=1):
        remote_path = posixpath.join(phone_dir, rel)
        remote_parent = posixpath.dirname(remote_path)
        log(f"[{idx}/{len(to_push)}] {rel}")
        run_adb(["shell", f'mkdir -p "{remote_parent}"'], check=False)
        res = run_adb(["push", str(fpath), remote_path], check=False)
        if res.returncode != 0:
            failed += 1
            log(f"  FAILED: {res.stderr.strip() or res.stdout.strip()}")
        else:
            pushed += 1
            known_state[rel] = size

    STATE_FILE.write_text(json.dumps(known_state, indent=2), encoding="utf-8")

    if pushed > 0:
        log("Triggering Topsify rescan on phone...")
        run_adb(
            ["shell", "am", "start", "-n", "com.downtify.player/.ui.MainActivity", "-a", "com.downtify.player.ACTION_RESCAN"],
            check=False,
        )
        log(f"Done! Copied {pushed} file(s) and started Topsify rescan.")
    return (pushed, failed)


def main() -> None:
    parser = argparse.ArgumentParser(description="Sync newly added music to Topsify on your phone.")
    parser.add_argument("--source", type=Path, help="PC music folder")
    parser.add_argument("--dest", type=str, help="Phone music folder (e.g. /storage/XXXX-XXXX/Music/Downtify)")
    args = parser.parse_args()

    cfg = load_config()
    source_dir = args.source or Path(cfg.get("source_dir", DEFAULT_SOURCE_DIR))
    phone_dir = args.dest or cfg.get("phone_music_dir") or detect_phone_music_dir() or ""

    if not phone_dir:
        print("Could not auto-detect phone folder. Pass --dest /storage/XXXX-XXXX/Music/Downtify")
        sys.exit(1)

    try:
        sync_library(source_dir, phone_dir, log=print)
    except Exception as exc:
        print(f"ERROR: {exc}")
        sys.exit(1)


if __name__ == "__main__":
    main()
