#!/usr/bin/env bash
set -euo pipefail
mkdir -p /build/work/src
rm -rf /build/work/src/android /build/work/tests
cp -R /workspace/src/android /build/work/src/android
cp -R /workspace/tests /build/work/tests
cd /build/work/src/android
gradle=(./gradlew --no-daemon --console=plain --max-workers=4 -PmarketBuildDir=/build/app --project-cache-dir /build/project)
case "$1" in
    verify) "${gradle[@]}" :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug ;;
    assemble-debug)
        "${gradle[@]}" :app:assembleDebug
        dest="/dist/debug/market-viewer-$(<version.txt)-debug.apk"
        cp /build/app/outputs/apk/debug/app-debug.apk "$dest.tmp"
        mv "$dest.tmp" "$dest"
        ;;
    instrumented-test|screenshots|session-screenshots)
        export ANDROID_AVD_HOME
        ANDROID_AVD_HOME=$(mktemp -d /build/avd.XXXXXX)
        trap 'rm -rf "$ANDROID_AVD_HOME"' EXIT
        printf 'no\n' | avdmanager create avd --name market --package 'system-images;android-35;google_apis;x86_64' --device pixel_6
        emulator -avd market -timezone America/New_York -no-window -no-audio -no-boot-anim -no-metrics -no-snapshot -gpu swiftshader_indirect -accel on >/build/emulator.log 2>&1 &
        emulator_pid=$!
        trap 'kill "$emulator_pid" 2>/dev/null || true; wait "$emulator_pid" || true; rm -rf "$ANDROID_AVD_HOME"' EXIT
        timeout 90 adb wait-for-device
        timeout 210 sh -c 'until adb shell getprop sys.boot_completed | tr -d "\r" | grep -qx 1; do sleep 2; done'
        for option in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global "$option" 0; done
        adb shell settings put global auto_time_zone 0
        adb shell cmd alarm set-timezone America/New_York
        [[ $(adb shell getprop persist.sys.timezone | tr -d '\r') == America/New_York ]]
        adb shell input keyevent KEYCODE_WAKEUP
        adb shell wm dismiss-keyguard
        if [[ $1 != instrumented-test ]]; then
            "${gradle[@]}" :app:installDebug :app:installDebugAndroidTest
            bash /workspace/docker/capture_screenshots.sh "$1"
        else
            adb shell cmd connectivity airplane-mode enable
            "${gradle[@]}" :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.notAnnotation=info.zhuoyin.marketviewer.CaptureOnly
        fi
        ;;
esac
cd /build
rm -rf /build/work
