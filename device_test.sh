#!/bin/bash
# On-device smoke test for the CTA shim. Run only when the device is free and
# device testing is authorized. Does not flash, wipe or reboot anything.
# Does not touch Photo Pro / camera apps / GameEnhancer.
set -u
SERIAL="${SERIAL:-QV72077F2Z}"
HERE="$(cd "$(dirname "$0")" && pwd)"
SHIM="$HERE/build/CTAShim.apk"
OUT="$HERE/device_logs"
mkdir -p "$OUT"

echo "== serial"; adb -s "$SERIAL" get-serialno
echo "== current state"
adb -s "$SERIAL" shell pm path com.sonymobile.cta || true
adb -s "$SERIAL" shell pm path com.sonymobile.smartoptimizer || true
adb -s "$SERIAL" shell pm path jp.co.sony.mc.poprovider || true

if [ "${1:-}" = "--cleanup" ]; then
    echo "== cleanup: uninstall shim"
    adb -s "$SERIAL" uninstall com.sonymobile.cta || true
    exit 0
fi

echo "== install shim"
adb -s "$SERIAL" install -r -d "$SHIM" || exit 1
adb -s "$SERIAL" shell dumpsys package com.sonymobile.cta \
    | grep -A6 PowerOptimizerService | tee "$OUT/dumpsys_shim.txt"

echo "== clear log and launch PowerOptimizer"
adb -s "$SERIAL" logcat -c
adb -s "$SERIAL" shell am start -n com.sonymobile.smartoptimizer/.MainActivity
sleep 4

adb -s "$SERIAL" logcat -d -s SmartOptMainUI SmartOptService SmartOpt-AppEntry \
    AndroidRuntime ActivityManager | tail -200 | tee "$OUT/logcat_bind.txt"
adb -s "$SERIAL" shell dumpsys activity services com.sonymobile.cta \
    | tee "$OUT/dumpsys_service.txt"
adb -s "$SERIAL" exec-out screencap -p > "$OUT/main.png"

echo "== shim prefs (adb root required for /data/data)"
adb -s "$SERIAL" shell cat /data/data/com.sonymobile.cta/shared_prefs/cta_shim.xml \
    2>/dev/null | tee "$OUT/cta_shim_prefs.xml" || true

echo "== done. Inspect $OUT"
