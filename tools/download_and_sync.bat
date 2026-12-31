@echo off
setlocal
set "MUSIC_DIR=C:\Users\eber_johns\Music"

echo === Topsify Download ^& Sync ===
echo.
set /p QUERY="Paste Spotify/YouTube link or song name (or press Enter to just sync): "

if not "%QUERY%"=="" (
    where spotdl >nul 2>nul
    if errorlevel 1 (
        echo.
        echo spotdl is not installed yet. Install it once with:
        echo   pip install spotdl
        echo Or download songs with downtify into %MUSIC_DIR% and press Enter to sync.
        pause
        exit /b 1
    )
    echo.
    echo Downloading into %MUSIC_DIR% ...
    spotdl download "%QUERY%" --output "%MUSIC_DIR%\{artist}\{album}\{artists} - {title}.{output-ext}" --format mp3 --lyrics synced
)

echo.
python "%~dp0sync_music.py"
pause
