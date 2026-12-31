#!/usr/bin/env bash
# Build and install on the connected phone, keeping app data (in-place update).
# Usage: scripts/install.sh [debug|release]   (default: release)
set -euo pipefail
cd "$(dirname "$0")/.."

variant="${1:-release}"
case "$variant" in
  debug) task=assembleDebug ;;
  release) task=assembleRelease ;;
  *) echo "Unknown variant: $variant (debug|release)" >&2; exit 1 ;;
esac
apk="app/build/outputs/apk/${variant}/app-${variant}.apk"

if ! grep -q '^aht.storeFile=' "${GRADLE_USER_HOME:-$HOME/.gradle}/gradle.properties" 2>/dev/null; then
  echo "No personal signing key configured (aht.* in ~/.gradle/gradle.properties)." >&2
  echo "Refusing to install: an APK signed with another key can't update the one on the phone (same key as its siblings)." >&2
  exit 1
fi

pkg=dev.eduarddragu.anotherlauncher
homes=(-a android.intent.action.MAIN -c android.intent.category.HOME)
home() { adb shell cmd package resolve-activity --brief "${homes[@]}" | tail -1 | tr -d '\r'; }

./gradlew -q "$task"
before="$(home)"
adb install -r "$apk"
# Replacing the app in use as Home can make Android forget the choice, though its role still names it: only a real change sets it again.
sleep 3
if [[ "$before" == "$pkg/"* && "$(home)" != "$before" ]]; then
  other="$(adb shell cmd package query-activities --brief "${homes[@]}" | tr -d ' \r' | grep / | grep -v "^$pkg/" | head -1)"
  adb shell cmd package set-home-activity "$other" >/dev/null
  adb shell cmd package set-home-activity "$before" >/dev/null
  echo "Set as Home again: $(home)"
fi
# Release builds: compile ahead of time right away instead of waiting for the phone to do it overnight.
if [ "$variant" = release ]; then adb shell cmd package compile -m speed -f "$pkg" >/dev/null; fi
# While the app was being replaced Android may have put another launcher on screen. Only then: on our own Home this would open the list.
if [[ "$(home)" == "$pkg/"* ]] && ! adb shell dumpsys activity activities | grep "Hist .*$pkg/" >/dev/null; then adb shell am start "${homes[@]}" >/dev/null; fi
echo "Installed ${variant} build."
