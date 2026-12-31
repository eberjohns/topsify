import os
import shutil
import subprocess
import sys
import threading
import tkinter as tk
from pathlib import Path
from tkinter import filedialog, messagebox, scrolledtext

from sync_music import (
    DEFAULT_SOURCE_DIR,
    detect_phone_music_dir,
    is_device_connected,
    list_storage_roots,
    load_config,
    run_adb,
    save_config,
    sync_library,
)


class TopsifyHelperApp:
    def __init__(self, root: tk.Tk) -> None:
        self.root = root
        self.root.title("Topsify Download & Sync Helper — by eberjohns")
        self.root.geometry("680x560")
        self.root.configure(bg="#121212")
        self.root.resizable(True, True)

        cfg = load_config()
        initial_source = cfg.get("source_dir", str(DEFAULT_SOURCE_DIR))
        initial_dest = cfg.get("phone_music_dir", "")

        self.source_var = tk.StringVar(value=initial_source)
        self.dest_var = tk.StringVar(value=initial_dest)
        self.query_var = tk.StringVar()
        self.busy = False

        self._build_ui()
        if not initial_dest:
            self._auto_detect_dest(silent=True)

    def _build_ui(self) -> None:
        bg = "#121212"
        card = "#181818"
        entry_bg = "#242424"
        fg = "#FFFFFF"
        muted = "#B3B3B3"
        green = "#1ED760"

        header = tk.Frame(self.root, bg=bg)
        header.pack(fill="x", padx=18, pady=(14, 8))
        tk.Label(header, text="Topsify Helper", fg=green, bg=bg, font=("Segoe UI", 18, "bold")).pack(side="left")
        tk.Label(header, text="© 2026 eberjohns", fg=muted, bg=bg, font=("Segoe UI", 9)).pack(side="right", pady=(6, 0))

        # Folders card
        folder_frame = tk.Frame(self.root, bg=card, padx=14, pady=12)
        folder_frame.pack(fill="x", padx=18, pady=6)

        tk.Label(folder_frame, text="PC Music Folder (Source)", fg=fg, bg=card, font=("Segoe UI", 10, "bold")).grid(row=0, column=0, sticky="w")
        src_entry = tk.Entry(folder_frame, textvariable=self.source_var, bg=entry_bg, fg=fg, insertbackground=fg, relief="flat", font=("Segoe UI", 10))
        src_entry.grid(row=1, column=0, sticky="ew", pady=(4, 10), ipady=5)
        tk.Button(folder_frame, text="Browse...", command=self._browse_source, bg="#282828", fg=fg, relief="flat", padx=12, pady=4).grid(row=1, column=1, padx=(8, 0), pady=(4, 10))

        tk.Label(folder_frame, text="Phone Folder (Destination)", fg=fg, bg=card, font=("Segoe UI", 10, "bold")).grid(row=2, column=0, sticky="w")
        dst_entry = tk.Entry(folder_frame, textvariable=self.dest_var, bg=entry_bg, fg=fg, insertbackground=fg, relief="flat", font=("Segoe UI", 10))
        dst_entry.grid(row=3, column=0, sticky="ew", pady=(4, 2), ipady=5)
        dst_btns = tk.Frame(folder_frame, bg=card)
        dst_btns.grid(row=3, column=1, padx=(8, 0), pady=(4, 2))
        tk.Button(dst_btns, text="Browse...", command=self._browse_dest, bg="#282828", fg=fg, relief="flat", padx=10, pady=4).pack(side="left")
        tk.Button(dst_btns, text="Auto-Detect", command=lambda: self._auto_detect_dest(silent=False), bg="#282828", fg=fg, relief="flat", padx=10, pady=4).pack(side="left", padx=(6, 0))

        folder_frame.columnconfigure(0, weight=1)

        # Download & Sync card
        dl_frame = tk.Frame(self.root, bg=card, padx=14, pady=12)
        dl_frame.pack(fill="x", padx=18, pady=6)

        tk.Label(dl_frame, text="Download New Song / Album / Playlist (optional)", fg=fg, bg=card, font=("Segoe UI", 10, "bold")).pack(anchor="w")
        tk.Label(dl_frame, text="Paste a Spotify/YouTube link or song name, or leave blank to only sync new files.", fg=muted, bg=card, font=("Segoe UI", 9)).pack(anchor="w", pady=(2, 6))

        q_entry = tk.Entry(dl_frame, textvariable=self.query_var, bg=entry_bg, fg=fg, insertbackground=fg, relief="flat", font=("Segoe UI", 10))
        q_entry.pack(fill="x", ipady=6, pady=(0, 10))

        btn_row = tk.Frame(dl_frame, bg=card)
        btn_row.pack(fill="x")

        self.dl_sync_btn = tk.Button(
            btn_row,
            text="Download & Sync to Phone",
            command=self._on_download_and_sync,
            bg=green,
            fg="#000000",
            font=("Segoe UI", 10, "bold"),
            relief="flat",
            padx=14,
            pady=7,
        )
        self.dl_sync_btn.pack(side="left")

        self.sync_btn = tk.Button(
            btn_row,
            text="Sync Only",
            command=self._on_sync_only,
            bg="#282828",
            fg=fg,
            font=("Segoe UI", 10),
            relief="flat",
            padx=14,
            pady=7,
        )
        self.sync_btn.pack(side="left", padx=(8, 0))

        self.setup_btn = tk.Button(
            btn_row,
            text="Install / Update spotdl",
            command=self._on_install_spotdl,
            bg="#282828",
            fg=muted,
            font=("Segoe UI", 9),
            relief="flat",
            padx=10,
            pady=7,
        )
        self.setup_btn.pack(side="right")

        # Log area
        tk.Label(self.root, text="Activity Log", fg=muted, bg=bg, font=("Segoe UI", 9, "bold")).pack(anchor="w", padx=18, pady=(6, 2))
        self.log_box = scrolledtext.ScrolledText(
            self.root,
            bg="#0D0D0D",
            fg="#E5E5E5",
            insertbackground=fg,
            relief="flat",
            font=("Consolas", 9),
            state="disabled",
            height=11,
        )
        self.log_box.pack(fill="both", expand=True, padx=18, pady=(0, 14))

    def _log(self, msg: str) -> None:
        def append() -> None:
            self.log_box.configure(state="normal")
            self.log_box.insert("end", msg + "\n")
            self.log_box.see("end")
            self.log_box.configure(state="disabled")

        self.root.after(0, append)

    def _set_busy(self, busy: bool) -> None:
        def apply() -> None:
            self.busy = busy
            state = "disabled" if busy else "normal"
            self.dl_sync_btn.configure(state=state)
            self.sync_btn.configure(state=state)
            self.setup_btn.configure(state=state)

        self.root.after(0, apply)

    def _browse_source(self) -> None:
        chosen = filedialog.askdirectory(initialdir=self.source_var.get() or str(Path.home()))
        if chosen:
            self.source_var.set(chosen)
            cfg = load_config()
            cfg["source_dir"] = chosen
            save_config(cfg)

    def _browse_dest(self) -> None:
        if not is_device_connected():
            messagebox.showwarning("Phone Not Connected", "Connect your phone via USB with USB debugging enabled.")
            return

        win = tk.Toplevel(self.root)
        win.title("Browse Phone Folders")
        win.geometry("460x420")
        win.configure(bg="#121212")
        win.transient(self.root)
        win.grab_set()

        start_path = self.dest_var.get().strip()
        roots = list_storage_roots()
        if not start_path:
            start_path = roots[0][1] if roots else "/sdcard"
        path_var = tk.StringVar(value=start_path)

        roots_bar = tk.Frame(win, bg="#121212")
        roots_bar.pack(fill="x", padx=12, pady=(10, 4))
        for label, rpath in roots:
            tk.Button(
                roots_bar,
                text=label,
                command=lambda p=rpath: load_dir(p),
                bg="#282828",
                fg="#FFFFFF",
                relief="flat",
                padx=8,
                pady=4,
                font=("Segoe UI", 8),
            ).pack(side="left", padx=(0, 6))

        tk.Label(win, textvariable=path_var, fg="#B3B3B3", bg="#121212", font=("Segoe UI", 9), anchor="w").pack(fill="x", padx=12, pady=(4, 4))

        listbox = tk.Listbox(win, bg="#181818", fg="#FFFFFF", selectbackground="#1ED760", selectforeground="#000000", relief="flat", font=("Segoe UI", 10))
        listbox.pack(fill="both", expand=True, padx=12, pady=4)

        def load_dir(path: str) -> None:
            path_var.set(path)
            listbox.delete(0, "end")
            res = run_adb(["shell", f'ls -1p "{path}" 2>/dev/null'], check=False)
            dirs = sorted(ln.rstrip("/") for ln in res.stdout.splitlines() if ln.endswith("/"))
            for d in dirs:
                listbox.insert("end", d)

        def go_up() -> None:
            cur = path_var.get().rstrip("/")
            if cur and cur != "/":
                parent = cur.rsplit("/", 1)[0] or "/"
                load_dir(parent)

        def on_double_click(_event=None) -> None:
            sel = listbox.curselection()
            if not sel:
                return
            name = listbox.get(sel[0])
            cur = path_var.get().rstrip("/")
            load_dir(f"{cur}/{name}")

        def select_current() -> None:
            chosen = path_var.get().strip()
            if chosen:
                self.dest_var.set(chosen)
                cfg = load_config()
                cfg["phone_music_dir"] = chosen
                save_config(cfg)
            win.destroy()

        listbox.bind("<Double-Button-1>", on_double_click)

        btn_bar = tk.Frame(win, bg="#121212")
        btn_bar.pack(fill="x", padx=12, pady=10)
        tk.Button(btn_bar, text="Up (..)", command=go_up, bg="#282828", fg="#FFFFFF", relief="flat", padx=10, pady=5).pack(side="left")
        tk.Button(btn_bar, text="Cancel", command=win.destroy, bg="#282828", fg="#FFFFFF", relief="flat", padx=10, pady=5).pack(side="right")
        tk.Button(btn_bar, text="Use This Folder", command=select_current, bg="#1ED760", fg="#000000", font=("Segoe UI", 9, "bold"), relief="flat", padx=12, pady=5).pack(side="right", padx=(0, 8))

        load_dir(start_path)

    def _auto_detect_dest(self, silent: bool = False) -> None:
        if not is_device_connected():
            if not silent:
                messagebox.showwarning("Phone Not Connected", "Connect your phone via USB with USB debugging enabled.")
            return
        detected = detect_phone_music_dir()
        if detected:
            self.dest_var.set(detected)
            self._log(f"Detected phone folder: {detected}")
        elif not silent:
            messagebox.showinfo("Not Found", "Could not auto-detect Music/Downtify on your phone. Please enter the path manually.")

    def _on_install_spotdl(self) -> None:
        if self.busy:
            return
        self._set_busy(True)

        def worker() -> None:
            self._log("Installing/updating spotdl via pip...")
            try:
                proc = subprocess.Popen(
                    [sys.executable, "-m", "pip", "install", "--upgrade", "spotdl"],
                    stdout=subprocess.PIPE,
                    stderr=subprocess.STDOUT,
                    text=True,
                    encoding="utf-8",
                    errors="replace",
                )
                assert proc.stdout is not None
                for line in proc.stdout:
                    self._log(line.rstrip())
                rc = proc.wait()
                if rc == 0:
                    self._log("spotdl is ready!")
                else:
                    self._log(f"pip exited with code {rc}.")
            except Exception as exc:
                self._log(f"Setup error: {exc}")
            finally:
                self._set_busy(False)

        threading.Thread(target=worker, daemon=True).start()

    def _on_sync_only(self) -> None:
        if self.busy:
            return
        self._run_sync_task(query="")

    def _on_download_and_sync(self) -> None:
        if self.busy:
            return
        self._run_sync_task(query=self.query_var.get().strip())

    def _run_sync_task(self, query: str) -> None:
        source = Path(self.source_var.get().strip())
        dest = self.dest_var.get().strip()
        self._set_busy(True)

        def worker() -> None:
            try:
                if query:
                    if shutil.which("spotdl") is None:
                        self._log("ERROR: spotdl is not installed. Click 'Install / Update spotdl' first.")
                        self.root.after(
                            0,
                            lambda: messagebox.showerror(
                                "spotdl Missing",
                                "spotdl is not installed yet.\nClick 'Install / Update spotdl' first.",
                            ),
                        )
                        return

                    self._log(f"Downloading: {query}")
                    output_tpl = str(source / "{artist}" / "{album}" / "{artists} - {title}.{output-ext}")
                    proc = subprocess.Popen(
                        [
                            "spotdl", "download", query,
                            "--output", output_tpl,
                            "--format", "mp3",
                            "--lyrics", "synced",
                        ],
                        stdout=subprocess.PIPE,
                        stderr=subprocess.STDOUT,
                        text=True,
                        encoding="utf-8",
                        errors="replace",
                    )
                    assert proc.stdout is not None
                    failed_lines: list[str] = []
                    for line in proc.stdout:
                        clean = line.rstrip()
                        self._log(clean)
                        low = clean.lower()
                        if "error" in low or "failed" in low or "lookupError".lower() in low:
                            failed_lines.append(clean)
                    rc = proc.wait()
                    if rc != 0:
                        self._log("Download did not complete cleanly. Check the log above.")
                        self.root.after(
                            0,
                            lambda: messagebox.showwarning(
                                "Download Issue",
                                "The song could not be downloaded (not found or network/source error).\n"
                                "No partial files were pushed to your phone.",
                            ),
                        )
                        return
                    if failed_lines:
                        self._log("Note: Some tracks had download errors; syncing any tracks that succeeded.")

                pushed, failed = sync_library(source, dest, log=self._log)
                if failed > 0:
                    self.root.after(
                        0,
                        lambda: messagebox.showwarning(
                            "Sync Completed with Errors",
                            f"Copied {pushed} file(s), but {failed} file(s) failed.",
                        ),
                    )
            except Exception as exc:
                self._log(f"ERROR: {exc}")
                self.root.after(0, lambda: messagebox.showerror("Error", str(exc)))
            finally:
                self._set_busy(False)

        threading.Thread(target=worker, daemon=True).start()


def main() -> None:
    root = tk.Tk()
    TopsifyHelperApp(root)
    root.mainloop()


if __name__ == "__main__":
    main()
