#!/usr/bin/env bash
set -euo pipefail
pkg=info.zhuoyin.marketviewer
suites=${MARKET_CAPTURE_SUITES:-round8}
if [[ $suites == news-sheet || $suites == news-sheet-before ]]; then
    dest=/screenshots/v0.1.9-news-sheet
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    adb shell run-as "$pkg" rm -rf files/news-sheet
    if [[ $suites == news-sheet-before ]]; then
        phase=before
        methods=(coverAllAndNvda innerPortraitAllAndNvda innerLandscapeAllAndNvda beforeCoverChips)
    else
        phase=after
        methods=(coverAllAndNvda innerPortraitAllAndNvda innerLandscapeAllAndNvda afterCoverAmdRss afterInnerPortraitAmdRss afterCoverLoading afterCoverEmpty afterCoverFailed)
    fi
    for method in "${methods[@]}"; do
        result=$(adb shell am instrument -w -e releaseShots yes -e newsPhase "$phase" -e class "$pkg.NewsSheetCapture#$method" "$pkg.test/$pkg.MarketTestRunner")
        echo "$result"
        [[ $result == *'OK ('* ]]
    done
    for name in $(adb shell run-as "$pkg" ls files/news-sheet | tr -d '\r'); do
        [[ $name == *.png ]] || continue
        adb exec-out run-as "$pkg" cat "files/news-sheet/$name" > "$dest/$name"
    done
    exit 0
fi
if [[ $suites == round8k-pane || $suites == round8k-pane-before ]]; then
    dest=/screenshots/v0.1.9-pane-width
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    extra=()
    if [[ $suites == round8k-pane-before ]]; then
        extra=(-e r8kPhase before)
    fi
    if [[ $suites == round8k-pane ]]; then
        fresult=$(adb shell am instrument -w -e class "$pkg.PaneWidthFormulaDeviceTest" "$pkg.test/$pkg.MarketTestRunner")
        echo "$fresult"
        [[ $fresult == *'OK ('* ]]
        adb exec-out run-as "$pkg" cat files/round8k-pane/needs-after.tsv | tee /build/round8k-needs-after.tsv
    fi
    result=$(adb shell am instrument -w -e releaseShots yes "${extra[@]}" -e class "$pkg.PaneWidthDeviceTest" "$pkg.test/$pkg.MarketTestRunner")
    echo "$result"
    [[ $result == *'OK ('* ]]
    for name in $(adb shell run-as "$pkg" ls files/round8k-pane | tr -d '\r'); do
        case "$name" in
            *.png) adb exec-out run-as "$pkg" cat "files/round8k-pane/$name" > "$dest/$name" ;;
            *.tsv) adb exec-out run-as "$pkg" cat "files/round8k-pane/$name" > "/build/round8k-$name" ;;
        esac
    done
    exit 0
fi
if [[ $suites == round8j-resort ]]; then
    dest=/screenshots/v0.1.9-pnl-resort
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    result=$(adb shell am instrument -w -e releaseShots yes -e class "$pkg.PnlResortDeviceTest#headerSortCycleUsesLatestAfterRefreshZh" "$pkg.test/$pkg.MarketTestRunner")
    echo "$result"
    [[ $result == *'OK ('* ]]
    for name in $(adb shell run-as "$pkg" ls files/round8j-resort | tr -d '\r'); do
        [[ $name == *.png ]] || continue
        adb exec-out run-as "$pkg" cat "files/round8j-resort/$name" > "$dest/$name"
    done
    exit 0
fi
if [[ $suites == round8i-nav ]]; then
    dest=/screenshots/v0.1.9-splits
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    for method in pnlStaysAndKeepsScrollAcrossRefreshes pnlIgnoresTapsOnStaticAreas editPositionsKeepsInputAcrossRefreshesAndTaps detailLotsSheetSurvivesRefreshes; do
        result=$(adb shell am instrument -w -e releaseShots yes -e class "$pkg.RefreshNavigationDeviceTest#$method" "$pkg.test/$pkg.MarketTestRunner")
        echo "$result"
        [[ $result == *'OK ('* ]]
    done
    for name in $(adb shell run-as "$pkg" ls files/round8i-nav | tr -d '\r'); do
        [[ $name == *.png ]] || continue
        adb exec-out run-as "$pkg" cat "files/round8i-nav/$name" > "$dest/$name"
    done
    exit 0
fi
if [[ $suites == round8i ]]; then
    dest=/screenshots/v0.1.9-splits
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    for method in newLotWithPastDateAndEarlierSplitSavesAsTyped savedLotAdjustsForLaterSplitAndReverseSplit; do
        result=$(adb shell am instrument -w -e releaseShots yes -e class "$pkg.LotTableDeviceTest#$method" "$pkg.test/$pkg.MarketTestRunner")
        echo "$result"
        [[ $result == *'OK ('* ]]
    done
    for name in $(adb shell run-as "$pkg" ls files/round8i | tr -d '\r'); do
        [[ $name == *.png ]] || continue
        adb exec-out run-as "$pkg" cat "files/round8i/$name" > "$dest/$name"
    done
    exit 0
fi
if [[ $suites == round8g || $suites == round8g-before ]]; then
    dest=/screenshots/v0.1.9-pnl-opendate
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    if [[ $suites == round8g-before ]]; then
        result=$(adb shell am instrument -w -e widgetSuite widget-r8g -e widgetPrefix before -e releaseShots yes -e class "$pkg.WidgetComparison" "$pkg.test/$pkg.MarketTestRunner")
        echo "$result"
        [[ $result == *'OK ('* ]]
        for name in $(adb shell run-as "$pkg" ls files/widget-r8g | tr -d '\r'); do
            if [[ $name == geometry.tsv ]]; then
                adb exec-out run-as "$pkg" cat "files/widget-r8g/$name" > /build/widget-r8g-before-geometry.tsv
            fi
            [[ $name == *.png ]] || continue
            adb exec-out run-as "$pkg" cat "files/widget-r8g/$name" > "$dest/$name"
        done
        exit 0
    fi
    for test in PnlTableDeviceTest LotTableDeviceTest ChartCrosshairAndSwipeTest; do
        result=$(adb shell am instrument -w -e releaseShots yes -e class "$pkg.$test" "$pkg.test/$pkg.MarketTestRunner")
        echo "$result"
        [[ $result == *'OK ('* ]]
    done
    for name in $(adb shell run-as "$pkg" ls files/round8g | tr -d '\r'); do
        [[ $name == *.png ]] || continue
        adb exec-out run-as "$pkg" cat "files/round8g/$name" > "$dest/$name"
    done
    result=$(adb shell am instrument -w -e widgetSuite widget-r8g -e widgetPrefix after -e releaseShots yes -e class "$pkg.WidgetComparison" "$pkg.test/$pkg.MarketTestRunner")
    echo "$result"
    [[ $result == *'OK ('* ]]
    for name in $(adb shell run-as "$pkg" ls files/widget-r8g | tr -d '\r'); do
        if [[ $name == geometry.tsv ]]; then
            adb exec-out run-as "$pkg" cat "files/widget-r8g/$name" > /build/widget-r8g-after-geometry.tsv
        fi
        [[ $name == *.png ]] || continue
        adb exec-out run-as "$pkg" cat "files/widget-r8g/$name" > "$dest/$name"
    done
    exit 0
fi
if [[ $suites == pnl-columns ]]; then
    dest=/screenshots/v0.1.9-widgets3
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    result=$(adb shell am instrument -w -e releaseShots yes -e class "$pkg.PnlTableDeviceTest" "$pkg.test/$pkg.MarketTestRunner")
    echo "$result"
    [[ $result == *'OK ('* ]]
    for name in $(adb shell run-as "$pkg" ls files/round8f | tr -d '\r'); do
        [[ $name == pnl-r8f-*.png ]] || continue
        adb exec-out run-as "$pkg" cat "files/round8f/$name" > "$dest/$name"
    done
    exit 0
fi
if [[ $suites == round8 || $suites == widget-columns || $suites == widget-icons || $suites == widget-tall ]]; then
    dest=/screenshots/v0.1.9
    tests=(WidgetComparison Round8DeviceTest)
    directory=v019
    args=()
    if [[ $suites != round8 ]]; then
        dest=/screenshots/v0.1.9-widgets
        tests=(WidgetComparison)
        if [[ $suites == widget-icons ]]; then dest=/screenshots/v0.1.9-widgets2; fi
        if [[ $suites == widget-tall ]]; then
            dest=/screenshots/v0.1.9-widgets3
            tests+=(Round8DeviceTest#chartHorizontalFlingPagesBetweenTradingDays
                Round8DeviceTest#bothNewsEntriesOpenOnDemandAndArticlesOpenInBrowser
                ExactAlarmHintTest#exactAlarmHintOpensAppAccessForOneMinuteOnly)
        fi
        directory=$suites
        args=(-e widgetSuite "$suites")
    fi
    mkdir -p "$dest"
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    for test in "${tests[@]}"; do
        if [[ $suites == widget-tall && $test != WidgetComparison ]]; then directory=v019; fi
        if [[ $test == ExactAlarmHintTest#exactAlarmHintOpensAppAccessForOneMinuteOnly ]]; then
            adb shell cmd appops set "$pkg" SCHEDULE_EXACT_ALARM deny
        fi
        result=$(adb shell am instrument -w "${args[@]}" -e releaseShots yes -e class "$pkg.$test" "$pkg.test/$pkg.MarketTestRunner")
        for name in $(adb shell run-as "$pkg" ls "files/$directory" | tr -d '\r'); do
            if [[ $suites != round8 && $name == geometry.tsv ]]; then
                adb exec-out run-as "$pkg" cat "files/$directory/$name" > /build/widget-geometry.tsv
            fi
            [[ $name == *.png ]] || continue
            adb exec-out run-as "$pkg" cat "files/$directory/$name" > "$dest/$name"
        done
        if [[ $result != *'OK ('* ]]; then
            sed -nE '/AssertionError|^[[:space:]]*at info.zhuoyin.marketviewer|^java.lang.|^FAILURES|Exception|^Failed|Reason:/p' <<< "$result"
            exit 1
        fi
    done
    if [[ $suites == widget-tall ]]; then
        adb shell cmd connectivity airplane-mode disable
        for access in deny allow; do
            adb shell cmd appops set "$pkg" SCHEDULE_EXACT_ALARM "$access"
            result=$(adb shell am instrument -w -e alarmAccess "$access" -e class "$pkg.AlarmTimingCapture" "$pkg.test/$pkg.MarketTestRunner")
            if [[ $result != *'OK (1 test)'* ]]; then echo "$result"; exit 1; fi
        done
        adb exec-out run-as "$pkg" cat files/round8-timing.tsv > /build/round8-timing.tsv
        for exact in true false; do
            for minutes in 1 5; do
                file="alarm-$exact-$minutes.txt"
                adb exec-out run-as "$pkg" cat "files/$file" > "/build/$file"
            done
        done
    fi
    exit 0
fi
if [[ $suites =~ (^|[[:space:]])(idleFrames|handoff|editLive|keyboard)($|[[:space:]]) ]]; then
    dest=/screenshots/v0.1.8
    mkdir -p "$dest" /build/v018
    adb shell cmd connectivity airplane-mode enable
    adb shell cmd uimode night yes
    adb shell cmd overlay disable --user 0 com.android.systemui.emulation.pixel_6
    adb shell settings put secure show_ime_with_hard_keyboard 1
    for suite in $suites; do
        class=Round7Capture
        if [[ $suite == idleFrames ]]; then
            class=IdleRedrawTest
            adb shell settings put global animator_duration_scale 1
        else
            adb shell settings put global animator_duration_scale 0
        fi
        result=$(adb shell am instrument -w -e class "$pkg.$class#$suite" "$pkg.test/$pkg.MarketTestRunner")
        if [[ $suite == idleFrames ]]; then
            mkdir -p /build/v019
            adb exec-out run-as "$pkg" cat files/v019/idle.tsv > /build/v019/idle.tsv
        fi
        for name in $(adb shell run-as "$pkg" ls files/v018 | tr -d '\r'); do
            case "$name" in
                *.png) adb exec-out run-as "$pkg" cat "files/v018/$name" > "$dest/$name" ;;
                idle.tsv|times.tsv|keyboard.tsv) adb exec-out run-as "$pkg" cat "files/v018/$name" > "/build/v018/$name" ;;
            esac
        done
        if [[ $result != *'OK (1 test)'* ]]; then
            echo "$suite failed"
            sed -nE '/AssertionError|^Reason:|^Failed to|^FAILURES|Exception|^[[:space:]]*at info.zhuoyin.marketviewer/p' <<< "$result"
            exit 1
        fi
        echo "$suite passed"
    done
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
