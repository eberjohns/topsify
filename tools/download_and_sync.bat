@echo off
setlocal
set "MUSIC_DIR=%USERPROFILE%\Music"

echo === Topsify Download ^& Sync ===
echo.
set /p QUERY="Paste Spotify/YouTube link or song name (or press Enter to just sync): "

if not "%QUERY%"=="" (
    where spotdl >nul 2>nul
    if errorlevel 1 (
        echo.
        echo spotdl is not installed yet. Double-click setup_tools.bat first.
        pause
        exit /b 1
    )
    echo.
    echo Downloading into %MUSIC_DIR% ...
    spotdl download "%QUERY%" --output "%MUSIC_DIR%\{artist}\{album}\{artists} - {title}.{output-ext}" --format mp3 --lyrics synced
    if errorlevel 1 (
        echo.
        echo Download failed or song was not found. Sync skipped.
        pause
        exit /b 1
    )
)

echo.
python "%~dp0sync_music.py"
pause
