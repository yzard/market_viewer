# Market Viewer 0.1.4 capture manifest

The five matched pairs show the installed 0.1.3 and 0.1.4 debug APKs on the same disposable Pixel 6 emulator. All times below use America/New_York on Sunday, December 6, 2026 (EST).

## Capture times and files

| PNG in each directory | Before, emulator EST | After, emulator EST | What changed |
| --- | --- | --- | --- |
| [list-header-dark.png](after/list-header-dark.png) | 10:48 PM | 10:48:03 PM | The list pairs “Mon Dec 7 trading day” with “Sun 10:48 PM EST” and shows “Capsules: Close · Fri Dec 4” below. |
| [list-zh-CN-dark.png](after/list-zh-CN-dark.png) | 10:48 PM | 10:48:07 PM | With zh-CN active, the date changes from “十二月 6” to “December 6”. The session stays in English. |
| [widget-2x2-close-dark.png](after/widget-2x2-close-dark.png) | 10:48:18 PM | 10:48:18 PM | “Close · Dec 4” changes to “Close · Fri Dec 4”. |
| [widget-2x4-close-dark.png](after/widget-2x4-close-dark.png) | 10:48:25 PM | 10:48:25 PM | “Fri close” changes to “Close · Fri Dec 4” next to “☾ Mon Dec 7 day”. |
| [widget-4x4-close-dark.png](after/widget-4x4-close-dark.png) | 10:48:33 PM | 10:48:32 PM | “Close: Fri Dec 4” changes to “Close · Fri Dec 4”. The opposite caption identifies the trading day. |
| [detail-overnight-dark.png](after/detail-overnight-dark.png) | Additional after capture | 10:48:10 PM | The NVDA detail pairs the Monday trading day with the Sunday 10:39 PM quote. The chart reports prints through 10:48 PM. |

The before list captures record device time to the minute. The host wrote them at 11:30:17 PM and 11:30:20 PM EST. The screenshot harness recorded the widget times on the emulator.

[Before captures](before/) · [After captures](after/) · [Side-by-side comparisons](compare/)

## Method

The emulator used Android 15 (API 35), Pixel Launcher, a 1080 × 2400 display at 420 dpi, and dark mode. The Android SDK and emulator ran in Docker with KVM. Both captures used the same APK install and upgrade path. The before run installed the existing 0.1.3 APK from dist without rebuilding it. The after run installed the exported 0.1.4 APK over it with adb.

The capture used the saved watchlist quotes from the earlier December 6 emulator run. The seed set the refresh interval to Manual and retained the original quote prices and fetch timestamps. The newest fetch was at 10:39:43 PM EST. The medium and large widgets show that cached time as “Sun 10:39 PM”. The device clock started at 10:48 PM for each matched run. These images exercise presentation with repeatable data. The separate periodic regression exercises fetch dispatch.

The list captures used adb screencap. The capture set the app language with adb shell cmd locale set-app-locales and restarted the activity. The same procedure ran with en-US and zh-CN. UI Automator recorded the displayed text for each locale. After capture, the app locale was en-US and the device configuration was en-rUS. The detail capture opened NVDA and waited for its chart.

The existing ScreenshotCapture.launcherWidgets harness pinned each provider on a fresh Pixel Launcher workspace. The launcher reported widths of 172 dp for the small widget and 360 dp for the medium and large widgets. The capture used the launcher cards at their reported sizes. The narrow fallback below 155 dp is covered by a JVM test.

All source captures are full-screen PNGs. The comparison files show the baseline or agy design on the left and 0.1.4 on the right. Widget comparisons crop the launcher wallpaper. Each panel retains its aspect ratio. The English list mockup is the design reference for both locales.

## APK identity

| Installed APK | Bytes | SHA-256 |
| --- | ---: | --- |
| market-viewer-0.1.3-debug.apk | 12,033,795 | d1d3916d22b4a29aaa5ff66430c4b52415bb8b6dacaf9836b02abbf13d631207 |
| market-viewer-0.1.4-debug.apk | 12,056,321 | 9abcb3519f46a2d33a7fb45419a8e6aa7638c51bfc6132f169c190adfc64e652 |

The installed 0.1.4 package reported version code 5. Its base APK matched the SHA-256 of the exported APK.
