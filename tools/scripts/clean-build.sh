#!/usr/bin/env bash
#
# clean-build.sh — reliably clean Gradle build output for the BuildPali workspace.
#
# Unix counterpart of clean-build.ps1. On Linux/macOS the Windows file-lock problem
# that motivated the old scratch/safe_clean_build.py rename hack does not occur, so a
# plain `gradlew clean` (after stopping the daemon) is enough. The workspace root is
# auto-detected via settings.gradle.kts, so there are no hard-coded paths.
#
# Flags:
#   --purge-old-backups   also delete any legacy build_old_* directories
#
set -euo pipefail

PURGE_OLD=0
for arg in "$@"; do
  case "$arg" in
    --purge-old-backups) PURGE_OLD=1 ;;
    *) echo "Unknown option: $arg" >&2; exit 2 ;;
  esac
done

# Repo root = nearest ancestor containing settings.gradle.kts
dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
while [ "$dir" != "/" ] && [ ! -f "$dir/settings.gradle.kts" ]; do
  dir="$(dirname "$dir")"
done
[ -f "$dir/settings.gradle.kts" ] || { echo "Could not locate settings.gradle.kts" >&2; exit 1; }
repo="$dir"
echo "Workspace: $repo"

echo "Stopping Gradle daemon..."
"$repo/gradlew" --stop || true

if [ "$PURGE_OLD" -eq 1 ]; then
  echo "Purging legacy build_old_* backup dirs..."
  find "$repo" -type d -name 'build_old_*' -prune -exec rm -rf {} + 2>/dev/null || true
fi

echo "Running gradlew clean..."
"$repo/gradlew" clean

echo "Clean complete."
