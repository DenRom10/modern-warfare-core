#!/usr/bin/env bash
set -euo pipefail

echo "============================================================"
echo " Modern Warfare Core - Automatic Build, Mods & GitHub Sync"
echo "============================================================"
echo

MOD_VER="10.0.0"
if [ -f "gradle.properties" ]; then
  MOD_VER=$(grep '^mod_version=' gradle.properties | cut -d'=' -f2 | tr -d '\r')
fi

if ! command -v java >/dev/null 2>&1; then
  echo "[ERROR] Java 17 not found!"
  echo "Install Eclipse Temurin JDK 17 from https://adoptium.net/ and run again."
  exit 1
fi

MODS_ARG=()
if [ -f ".mwc_mods_dir" ]; then
  SAVED_MODS_DIR=$(tr -d '\r\n' < .mwc_mods_dir)
  if [ -n "$SAVED_MODS_DIR" ]; then
    MODS_ARG=("-PmodsDir=${SAVED_MODS_DIR}")
  fi
else
  echo "[First Run] Leave empty to use default Minecraft mods folder (~/.minecraft/mods)."
  read -r -p "Custom mods folder path (ENTER for default): " CUSTOM_DIR
  printf "%s" "$CUSTOM_DIR" > .mwc_mods_dir
  if [ -n "$CUSTOM_DIR" ]; then
    MODS_ARG=("-PmodsDir=${CUSTOM_DIR}")
  fi
fi

echo
echo "[1/3] Building v${MOD_VER} and installing JAR into Minecraft mods folder..."
chmod +x ./gradlew
./gradlew installMod "${MODS_ARG[@]}"

echo
echo "[2/3] Checking Git & GitHub setup..."
if ! command -v git >/dev/null 2>&1; then
  echo "[WARN] Git is not installed - mod WAS installed to mods folder, skipping GitHub sync."
  exit 0
fi

if [ ! -d ".git" ]; then
  echo "Initializing Git repository..."
  git init
  git branch -M main
fi

REMOTE_URL=$(git remote get-url origin 2>/dev/null || true)
if [ -z "$REMOTE_URL" ]; then
  echo
  echo "[First Run] Enter your empty GitHub repository URL to enable auto-upload:"
  echo "Example: https://github.com/USERNAME/modern-warfare-core.git"
  read -r -p "GitHub repo URL (or ENTER to skip GitHub): " NEW_REMOTE
  if [ -n "$NEW_REMOTE" ]; then
    git remote add origin "$NEW_REMOTE"
    REMOTE_URL="$NEW_REMOTE"
  fi
fi

if [ -z "$REMOTE_URL" ]; then
  echo "[DONE] Mod v${MOD_VER} installed to Minecraft mods folder! (GitHub sync skipped.)"
  exit 0
fi

echo
echo "[3/3] Automatically committing and pushing v${MOD_VER} to GitHub..."
git add -A
if ! git diff --cached --quiet; then
  git commit -m "Release v${MOD_VER}"
else
  echo "No new file changes to commit."
fi

git push -u origin HEAD

echo
echo "============================================================"
echo " SUCCESS!"
echo " 1. Installed modern_warfare_core-${MOD_VER}.jar to mods folder"
echo " 2. Pushed v${MOD_VER} to GitHub"
echo " 3. GitHub Actions will auto-publish Release v${MOD_VER}"
echo "============================================================"
