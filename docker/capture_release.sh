#!/usr/bin/env bash
set -euo pipefail
pkg=info.zhuoyin.marketviewer
if [[ ${MARKET_CAPTURE_SUITES:-} == idleFrames ]]; then
    mkdir -p /build/v018
    adb shell settings put global animator_duration_scale 1
    adb shell cmd connectivity airplane-mode enable
    result=$(adb shell am instrument -w -e class "$pkg.IdleRedrawTest#idleFrames" "$pkg.test/$pkg.MarketTestRunner")
    adb exec-out run-as "$pkg" cat files/v018/idle.tsv > /build/v018/idle.tsv
    if [[ $result != *'OK (1 test)'* ]]; then
        sed -nE '/AssertionError|^FAILURES/p' <<< "$result"
        exit 1
    fi
    exit 0
fi
dest=/screenshots/v0.1.7
mkdir -p "$dest" /build/v017
adb shell settings put secure show_ime_with_hard_keyboard 0
adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
adb shell cmd uimode night yes
failed=0
for suite in ${MARKET_CAPTURE_SUITES:-dropdowns overnightWidgets regularWidgets preWidget postWidget}; do
    class=ReleaseCapture
    if [[ $suite == liveObservation ]]; then class=LiveObservationCapture; fi
    result=$(adb shell am instrument -w -e class "$pkg.$class#$suite" "$pkg.test/$pkg.MarketTestRunner")
    if [[ $result != *'OK (1 test)'* ]]; then
        echo "$suite failed"
        # Only instrumentation assertions and application stack frames go to the build log.
        sed -nE '/AssertionError|^[[:space:]]*at info.zhuoyin.marketviewer|^java.lang.|^FAILURES/p' <<< "$result"
        failed=1
    fi
    for name in $(adb shell run-as "$pkg" ls files/v017 | tr -d '\r'); do
        case "$name" in
            *.png) adb exec-out run-as "$pkg" cat "files/v017/$name" > "$dest/$name" ;;
            times.tsv|live.tsv|widgets.tsv) adb exec-out run-as "$pkg" cat "files/v017/$name" > "/build/v017/$name" ;;
        esac
    done
done
exit "$failed"
