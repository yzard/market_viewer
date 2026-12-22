#!/usr/bin/env bash
set -euo pipefail
mkdir -p /build/work/src
rm -rf /build/work/src/android /build/work/tests
cp -R /workspace/src/android /build/work/src/android
cp -R /workspace/tests /build/work/tests
cd /build/work/src/android
gradle=(./gradlew --no-daemon --console=plain --max-workers=4 -PmarketBuildDir=/build/app --project-cache-dir /build/project)
case "$1" in
    release)
        [[ ${GITHUB_RUN_NUMBER:-} =~ ^[1-9][0-9]*$ ]] || { echo "Missing release build number" >&2; exit 2; }
        "${gradle[@]}" -PciVersionCode="$((10 + GITHUB_RUN_NUMBER))" \
            :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease
        ;;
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
            if [[ $1 == screenshots ]]; then bash /workspace/docker/capture_release.sh; else bash /workspace/docker/capture_screenshots.sh "$1"; fi
        else
            adb shell cmd connectivity airplane-mode enable
            "${gradle[@]}" :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.notAnnotation=info.zhuoyin.marketviewer.CaptureOnly
            # Gradle removes its installed APKs after connected tests.
            adb install -r /build/app/outputs/apk/debug/app-debug.apk >/dev/null
            adb install -r /build/app/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
            test_pkg=info.zhuoyin.marketviewer
            # Revoking exact-alarm access kills the app. Switch access outside its test process.
            adb shell cmd appops set "$test_pkg" SCHEDULE_EXACT_ALARM deny
            result=$(adb shell am instrument -w -e class "$test_pkg.ExactAlarmHintTest#exactAlarmHintOpensAppAccessForOneMinuteOnly" "$test_pkg.test/$test_pkg.MarketTestRunner")
            if [[ $result != *'OK (1 test)'* ]]; then echo "$result"; exit 1; fi
            adb shell cmd appops set "$test_pkg" SCHEDULE_EXACT_ALARM default
            echo 'Exact alarm access: 1 instrumentation test passed.'
            adb shell settings put global animator_duration_scale 1
            result=$(adb shell am instrument -w -e class "$test_pkg.IdleRedrawTest#idleFrames" "$test_pkg.test/$test_pkg.MarketTestRunner")
            if [[ $result != *'OK (1 test)'* ]]; then
                echo "$result"
                exit 1
            fi
            mkdir -p /build/v019
            adb exec-out run-as "$test_pkg" cat files/v019/idle.tsv > /build/v019/instrumented-idle.tsv
            echo 'Idle redraw: 1 instrumentation test passed.'
            adb shell settings put global animator_duration_scale 0
            # The Google APIs image allows root inside this disposable guest.
            adb root >/dev/null
            adb wait-for-device
            adb shell settings put system system_locales zh-CN
            adb shell setprop persist.sys.locale zh-CN
            # SettingsProvider writes its binary XML asynchronously. Restart only after
            # the locale reaches disk, or the old English setting can win at boot.
            timeout 15 adb shell 'until grep -aq zh-CN /data/system/users/0/settings_system.xml; do sleep 0.2; done'
            adb shell sync
            adb shell setprop sys.boot_completed 0
            adb shell stop
            adb shell start
            timeout 180 sh -c 'until adb shell getprop sys.boot_completed | tr -d "\r" | grep -qx 1; do sleep 2; done'
            timeout 90 sh -c 'until adb shell cmd activity get-config 2>/dev/null | grep -q "^config: zh"; do sleep 2; done'
            adb shell input keyevent KEYCODE_WAKEUP
            adb shell wm dismiss-keyguard
            result=$(adb shell am instrument -w -e class "$test_pkg.SystemLanguageTest" "$test_pkg.test/$test_pkg.MarketTestRunner")
            if [[ $result != *'OK (1 test)'* ]]; then
                sed -nE '/AssertionError|Exception|^Error in|^Reason:|^[[:space:]]*at info.zhuoyin.marketviewer|^FAILURES/p' <<< "$result"
                exit 1
            fi
            echo 'Chinese system locale: 1 instrumentation test passed.'
        fi
        ;;
esac
cd /build
rm -rf /build/work
