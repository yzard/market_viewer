# Market Viewer 0.1.8 release notes

The idle watchlist fell from 481 frames to zero in the same eight-second emulator test. Stock detail also drew zero frames in its v0.1.8 sample. The live dot now stays still between polls. The display clock still wakes once per minute. [Frame counts and reproduction steps](idle-redraw-evidence.md)

## Market behavior

Nasdaq holds its last eligible overnight trade from 03:55 until 04:00 Eastern. NYSE Arca accepts overnight trades through 03:59:59. At 04:00, each available US ticker shows the pre-market session and waits for its first eligible print. Later missing or older prints cannot replace that trade.

The list and detail use “Awaiting quote” and “等待报价”. Medium and large widgets use a waiting subtitle. The small widget centers the ticker and shows the session in its footer. The regular close remains the price used for the main quote.

Chinese headers use 美东时间 in winter and summer. The chart uses 美东. English timestamps retain EST and EDT. Headers and widget footers that name the trading day use “trading day” or “交易日”.

Foreground polls continue during Edit Watchlist. The position form keeps Save above the keyboard in both the wide dialog and the landscape sheet. When less than 180 dp remains, the entire form can scroll.

## Emulator captures

All times below are Eastern Standard Time on December 7, 2026. The capture time is the emulator's wall clock. The market clock comes from the test fixture.

The Docker emulator used a Pixel 6 profile, Android API 35, and America/New_York. Instrumentation opened the app in dark mode with airplane mode enabled. The tests used generated quotes and sales, plus the repository's December 4 NVDA chart replay. The editor used a clock that advanced from 10:15. The other captures used fixed clocks.

The capture tool scaled each full screen to 720 pixels wide. The portrait window measured 393 × 852 dp. The watchlist editor used 960 × 640 dp. The position form used 900 × 393 dp. The keyboard test also tapped Save in a 900 × 640 dp dialog. Both hosts saved the entered shares and cost with the keyboard open.

| Screenshot | Capture ET | Market ET | Visible result |
| --- | --- | --- | --- |
| [handoff-nasdaq-355-dark.png](shots/handoff-nasdaq-355-dark.png) | 04:57:27 | 03:55:00 | The poll omits the NVDA print. The row holds 137.02 from 03:54. Arca accepts a 03:55 VOO print. |
| [handoff-nasdaq-400-waiting-dark.png](shots/handoff-nasdaq-400-waiting-dark.png) | 04:57:28 | 04:00:03 | The Chinese NVDA header shows 盘前 and 等待报价 above the completed overnight trace. |
| [handoff-pre-print-dark.png](shots/handoff-pre-print-dark.png) | 04:57:29 | 04:00:36 | The first pre-market NVDA print is 139.40. The regular close remains 138.81. |
| [header-zh-timezone-dark.png](shots/header-zh-timezone-dark.png) | 04:57:28 | 04:00:03 | The full list header shows 美东时间. Each available row shows 盘前 and 等待报价. |
| [edit-watchlist-live-dark.png](shots/edit-watchlist-live-dark.png) | 04:57:42 | 10:15:00 onward | The two-pane editor stays open for another successful regular-session poll. The detail footer shows its updated time. |
| [position-form-landscape-ime-dark.png](shots/position-form-landscape-ime-dark.png) | 04:57:50 | 04:00:36 | The short landscape sheet shows Save Position above the Android keyboard. A physical tap saves 10 shares at 125. |

## Build and tests

All four repository commands passed (`verify`, `assemble-debug`, `instrumented-test`, and `screenshots`). The JVM suite passed 74 tests. The device suite passed 29 connected tests, the idle frame test, and the Chinese system-locale test. The screenshot command ran the frame test again and passed three additional capture tests. Android lint reported 0 errors and 64 warnings.

The exported debug APK is `dist/android/debug/market-viewer-0.1.8-debug.apk`. The package is `info.zhuoyin.marketviewer`, version name 0.1.8, version code 9. The APK contains 12,063,573 bytes. Its SHA-256 is `ba025ee5077a164cd39d25a8545bf892413d4692ee758a1b28c053558bf006ca`.

The session transitions and keyboard results use emulator fixtures. This release has no physical Fold or live-provider handoff measurement.
