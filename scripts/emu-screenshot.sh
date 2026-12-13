#!/usr/bin/env bash
# Installs the debug build on an emulator, makes Nirantara the home app and saves a screenshot.
#
#   scripts/emu-screenshot.sh [name]          -> build/emu-shots/<name>.png (default: home)
#   AVD=Medium_Phone scripts/emu-screenshot.sh  boots that AVD when no device is attached
#
# The SDK is read from ANDROID_HOME, else from local.properties (sdk.dir).
set -euo pipefail

cd "$(dirname "$0")/.."
name="${1:-home}"
sdk="${ANDROID_HOME:-$(sed -n 's/^sdk\.dir=//p' local.properties 2>/dev/null)}"
[ -n "$sdk" ] || { echo "STOP: Android SDK not found (set ANDROID_HOME or sdk.dir)" >&2; exit 1; }
adb="$sdk/platform-tools/adb"

if ! "$adb" get-state >/dev/null 2>&1; then
  avd="${AVD:-$("$sdk/emulator/emulator" -list-avds | head -n1)}"
  [ -n "$avd" ] || { echo "STOP: no device attached and no AVD to boot" >&2; exit 1; }
  echo "Booting $avd ..."
  nohup "$sdk/emulator/emulator" -avd "$avd" -no-audio -no-boot-anim -no-snapshot-save >/dev/null 2>&1 &
  "$adb" wait-for-device
fi
until [ "$("$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 2; done

./gradlew -q assembleDebug
"$adb" install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
"$adb" shell cmd package set-home-activity com.velocity.launcher/.ui.MainActivity >/dev/null
"$adb" shell am force-stop com.velocity.launcher
"$adb" shell input keyevent KEYCODE_HOME
sleep 4

mkdir -p build/emu-shots
out="build/emu-shots/$name.png"
"$adb" exec-out screencap -p > "$out"
echo "$out"
