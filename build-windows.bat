@echo off
setlocal
where java >nul 2>&1
if errorlevel 1 (
    echo JDK 21 is required. Install JDK 21, then re-run this file.
    pause
    exit /b 1
)
cd /d "%~dp0"
echo Building SpreeCore for Minecraft 1.21.11...
java Build.java --test
if errorlevel 1 (
    echo Build failed. Read the errors above.
    pause
    exit /b 1
)
echo Build finished. The server plugin is in the build folder.
pause
