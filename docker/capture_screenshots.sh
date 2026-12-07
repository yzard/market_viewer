#!/usr/bin/env bash
set -euo pipefail
pkg=info.zhuoyin.marketviewer
adb shell setprop log.tag.MarketSources DEBUG
adb shell settings put secure show_ime_with_hard_keyboard 0
# This headless Pixel 6 skin clips the lower half of the status clock.
adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
adb shell cmd uimode night yes
adb shell cmd statusbar collapse
adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
capture() {
    local result
    result=$(adb shell am instrument -w -e marketScreenshots disposable-api35 -e round3 "$round3" -e class "$pkg.ScreenshotCapture#$1" "$pkg.test/info.zhuoyin.marketviewer.MarketTestRunner")
    echo "$result"
    if [[ $result != *'OK (1 test)'* ]]; then
        mkdir -p /build/capture-diagnostics
        adb logcat -d -s CaptureMarket:I MarketSources:D '*:S'
        adb exec-out screencap -p > /build/capture-diagnostics/failure.png
        for file in $(adb shell run-as "$pkg" ls files | tr -d '\r' | grep -E '^(widget|app)-[a-z0-9-]+\.png$'); do
            adb exec-out run-as "$pkg" cat "files/$file" > "/build/capture-diagnostics/$file"
        done
    fi
    [[ $result == *'OK (1 test)'* ]]
}
round3=no
if [[ ${1:-} == session-screenshots ]]; then
    round3=yes
    for suite in overnightDetails launcherWidgets injectedDetails; do
        capture "$suite"
        for file in $(adb shell run-as "$pkg" ls files | tr -d '\r' | grep -E '^(detail-|widget-(2x2|2x4|4x4)-overnight|list-overnight).*\.png$|^capture-(times|charts)\.tsv$|^round3-quotes\.json$'); do
            adb exec-out run-as "$pkg" cat "files/$file" > "/screenshots/$file"
        done
    done
    exit 0
fi
# A short-lived local cache lets a capture retry use the same live prices for all frames.
# The instrumentation rejects expired snapshots. No session cookies or crumbs enter the file.
cache=/build/screenshot-market.json
adb shell pm clear "$pkg" >/dev/null
capture freshDefaults
adb shell pm clear "$pkg" >/dev/null
adb shell run-as "$pkg" mkdir -p files
if [[ -s $cache ]]; then adb shell -T run-as "$pkg" sh -c "'cat > files/capture-market.json'" < "$cache"; fi
capture loadMarket
adb exec-out run-as "$pkg" cat files/capture-market.json > "$cache.tmp"
mv "$cache.tmp" "$cache"
adb logcat -d -s MarketSources:D CaptureMarket:I '*:S'
failed=0
for suite in appScreens searchAndDetail launcherWidgets; do
    capture "$suite" || failed=1
done
[[ $failed == 0 ]]
for name in app-detail-{1d,1y}-{dark,light} app-detail-unavailable-dark app-unavailable-list-dark app-list-{dark,light} app-settings-{dark,light} app-search-dark app-news-dark widget-{2x2,2x4,4x4}-{dark,light} widget-4x4-dark-scrolled widget-2x4-light-scrolled; do
    adb exec-out run-as "$pkg" cat "files/$name.png" > "/screenshots/$name.png"
done
adb logcat -d -s CaptureMarket:I '*:S'
