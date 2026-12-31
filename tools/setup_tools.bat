@echo off
echo Installing / updating spotdl for Topsify Helper...
python -m pip install --upgrade spotdl
echo.
echo Checking adb...
where adb >nul 2>nul
if errorlevel 1 (
    echo WARNING: adb was not found on PATH. Connect Android Studio platform-tools to PATH.
) else (
    adb version
)
echo.
echo Setup complete! Double-click "Topsify Helper.vbs" to open the app.
pause
