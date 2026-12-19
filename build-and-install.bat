@echo off
chcp 65001 >nul
setlocal EnableExtensions
title Modern Warfare Core - Auto Build, Install ^& GitHub Sync

echo ============================================================
echo  Modern Warfare Core - Automatic Build, Mods ^& GitHub Sync
echo ============================================================
echo.

REM --- Read version from gradle.properties ---
set "MOD_VER=10.0.0"
if exist "gradle.properties" (
    for /f "tokens=2 delims==" %%V in ('findstr /B "mod_version=" gradle.properties') do set "MOD_VER=%%V"
)

REM --- Check Java ---
where java >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Java 17 not found!
    echo Install Eclipse Temurin JDK 17 from https://adoptium.net/ and run this script again.
    pause
    exit /b 1
)

REM --- Optional custom mods folder (remembered in .mwc_mods_dir) ---
set "MODS_ARG="
if exist ".mwc_mods_dir" (
    set /p SAVED_MODS_DIR=<".mwc_mods_dir"
    if not "%SAVED_MODS_DIR%"=="" set "MODS_ARG=-PmodsDir=%SAVED_MODS_DIR%"
) else (
    echo [First Run] Default Minecraft mods folder: %APPDATA%\.minecraft\mods
    set /p CUSTOM_DIR="Press ENTER for default, or paste custom mods folder path: "
    if not "%CUSTOM_DIR%"=="" (
        >".mwc_mods_dir" echo %CUSTOM_DIR%
        set "MODS_ARG=-PmodsDir=%CUSTOM_DIR%"
    ) else (
        >".mwc_mods_dir" echo.
    )
)

echo.
echo [1/3] Building v%MOD_VER% and installing JAR into Minecraft mods folder...
if "%MODS_ARG%"=="" (
    call gradlew.bat installMod
) else (
    call gradlew.bat installMod "%MODS_ARG%"
)
if errorlevel 1 (
    echo [ERROR] Gradle build failed. Make sure JDK 17 is active.
    pause
    exit /b 1
)

echo.
echo [2/3] Checking Git ^& GitHub setup...
where git >nul 2>nul
if errorlevel 1 (
    echo [WARN] Git is not installed - mod WAS installed to mods folder, skipping GitHub sync.
    echo Install Git from https://git-scm.com/ to enable automatic GitHub upload.
    pause
    exit /b 0
)

if not exist ".git" (
    echo Initializing Git repository...
    git init
    git branch -M main
)

set "REMOTE_URL="
for /f "delims=" %%R in ('git remote get-url origin 2^>nul') do set "REMOTE_URL=%%R"

if "%REMOTE_URL%"=="" (
    echo.
    echo [First Run] Enter your empty GitHub repository URL to enable auto-upload:
    echo Example: https://github.com/USERNAME/modern-warfare-core.git
    set /p NEW_REMOTE="GitHub repo URL (or press ENTER to skip GitHub): "
    if not "%NEW_REMOTE%"=="" (
        git remote add origin "%NEW_REMOTE%"
        set "REMOTE_URL=%NEW_REMOTE%"
    )
)

if "%REMOTE_URL%"=="" (
    echo [DONE] Mod v%MOD_VER% installed to Minecraft mods folder! (GitHub sync skipped.)
    pause
    exit /b 0
)

echo.
echo [3/3] Automatically committing and pushing v%MOD_VER% to GitHub...
git add -A
git diff --cached --quiet
if errorlevel 1 (
    git commit -m "Release v%MOD_VER%"
) else (
    echo No new file changes to commit.
)

git push -u origin HEAD
if errorlevel 1 (
    echo [WARN] Git push failed. Check your GitHub login or remote URL: %REMOTE_URL%
    pause
    exit /b 1
)

echo.
echo ============================================================
echo  SUCCESS!
echo  1. Installed modern_warfare_core-%MOD_VER%.jar to mods folder
echo  2. Pushed v%MOD_VER% to GitHub
echo  3. GitHub Actions will auto-publish Release v%MOD_VER%
echo ============================================================
pause
