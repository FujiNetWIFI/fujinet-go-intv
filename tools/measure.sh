#!/usr/bin/env bash
# Install the rig build on a device, run CONFIG or a cartridge, and print the
# app's frame, latency and sound figures (one line per 5 seconds). Nothing else
# touches the device while it measures: a screenshot alone costs frames.
#
#   tools/measure.sh <adb serial> <out dir> [cartridge] [seconds]
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
serial="$1"; out="$2"; cart="${3:-}"; secs="${4:-40}"
app=online.fujinet.go.intv.rig
adb="${ADB:-${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb}"
dev() { timeout "${T:-20}" "${adb}" -s "${serial}" "$@"; }
mkdir -p "${out}"

T=60 dev install -r -g app/build/outputs/apk/rig/app-rig.apk >/dev/null
dev shell setprop log.tag.intvperf VERBOSE
dev shell am force-stop "${app}"
dev shell input keyevent KEYCODE_WAKEUP      # a sleeping device never shows the activity
extra="--ez config true"
if [[ -n "${cart}" ]]; then
  dev push -q "${cart}" /data/local/tmp/fngo-cart
  dev shell "chmod 644 /data/local/tmp/fngo-cart
    run-as ${app} mkdir -p files
    run-as ${app} cp /data/local/tmp/fngo-cart files/test-cart.rom
    rm /data/local/tmp/fngo-cart"
  extra="--es cart test-cart.rom"
fi
sleep 1
dev logcat -c
dev shell am start -W -n "${app}/online.fujinet.go.intv.MainActivity" ${extra} | sed -n '/TotalTime/p' || true
sleep "${secs}"
dev logcat -d -v time -s intvperf intv AndroidRuntime DEBUG > "${out}/log.txt"
dev exec-out screencap -p > "${out}/screen.png"
cut -d' ' -f2- "${out}/log.txt"
