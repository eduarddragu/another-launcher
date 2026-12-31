#!/usr/bin/env bash
# Checks on the emulator that the swipe up from the bottom edge opens the list on Home, and only goes home from anywhere else,
# and that a tile can be dragged and resized. No unit test sees these break: run it after touching MainActivity or HomeTiles.
# Usage: scripts/check-gesture.sh [serial]   (default: emulator-5580, at 1008x2244, with the launcher as its Home, Camera and another app side by side on it)
set -euo pipefail

serial="${1:-emulator-5580}"
[[ "$serial" == emulator-* ]] || { echo "Only on an emulator: it taps and swipes on its own." >&2; exit 1; }
sh() { adb -s "$serial" shell "$@"; }
edge() { sh "input swipe 504 2215 504 1500 200; sleep 1.5"; }
failed=0
# expect <text on the screen> <what it checks>
expect() {
  if sh "uiautomator dump /sdcard/check.xml >/dev/null 2>&1; cat /sdcard/check.xml" | grep -q "text=\"$1\""; then echo "ok    $2"; else echo "FAIL  $2"; failed=1; fi
}
# <text> <1 left, 2 top>: where a text starts on the screen
at() { sh "uiautomator dump /sdcard/check.xml >/dev/null 2>&1; cat /sdcard/check.xml" | grep -o "text=\"$1\"[^>]*bounds=\"\[[0-9]*,[0-9]*" | grep -o '[0-9]*,[0-9]*$' | cut -d, -f"$2"; }
# <what it checks> <condition>
check() { if [ "$2" "$3" "$4" ]; then echo "ok    $1"; else echo "FAIL  $1 ($2 $3 $4)"; failed=1; fi; }
# <x> <y> <dx>: hold, then pull sideways
pull() { sh "input motionevent DOWN $1 $2; sleep 0.8; for i in 1 2 3 4 5 6; do input motionevent MOVE \$(($1 + $3 * i / 6)) $2; done; input motionevent UP $(($1 + $3)) $2; sleep 1.5"; }
home="SWIPE UP FOR EVERYTHING ELSE"
list="Search apps"

# From another app, so it starts on Home whatever was open.
sh "am start -a android.settings.SETTINGS >/dev/null 2>&1; sleep 2; input keyevent HOME; sleep 2"
expect "$home" "the home button, from an app, goes home"
for _ in 1 2; do
  edge; expect "$list" "on Home, the edge swipe opens the list"
  edge; expect "$home" "on the list, it goes back home"
done
sh "input swipe 504 1700 504 900 250; sleep 1.5"
expect "$list" "a swipe up in the middle opens the list too"
sh "am start -a android.settings.SETTINGS >/dev/null 2>&1; sleep 2"
edge; expect "$home" "from an app, the edge swipe goes home"
sh "input keyevent SLEEP; sleep 1; input keyevent WAKEUP; sleep 1; wm dismiss-keyguard; sleep 2"
expect "$home" "after unlocking, still home"
x="$(at Camera 1)"; y="$(($(at Camera 2) - 40))"
pull "$((x + 40))" "$y" 240; moved="$(at Camera 1)"
check "a tile held and dragged changes place" "$moved" -gt "$((x + 150))"
pull "$((moved + 40))" "$y" -240
check "and goes back" "$(at Camera 1)" -eq "$x"
# A wider tile can start one more row, and the rows get shorter: look for it every time.
resize() { y="$(($(at Camera 2) - 40))"; sh "input swipe $((x + 40)) $y $((x + 40)) $y 900; sleep 1"; sh "input tap $(($(at Resize 1) + 20)) $(($(at Resize 2) + 20)); sleep 1; input swipe $((x + 40)) $y $((x + 40 + $1)) $y 500; sleep 1.5"; }
resize 130
check "Resize, then a pull to the right, makes it wider" "$(at Camera 1)" -gt "$((x + 50))"
resize -130
check "and to the left, narrower" "$(at Camera 1)" -eq "$x"
sh "rm -f /sdcard/check.xml"
exit "$failed"
