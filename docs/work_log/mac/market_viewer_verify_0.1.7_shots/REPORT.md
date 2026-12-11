# market_viewer v0.1.7: device verification (Galaxy Z Fold 8, SM-F971U1, One UI)
Mon Dec 7, 2026, 04:02–04:18 AM ET (pre-market). Installed with `adb install -r --user 0` over 0.1.6; widgets and settings were kept.

## Install
- APK sha256 7953ba8df9c7cb1c82491b292f73ed5decdc89fed8024dc22e1f2bac39ad2bff (12,624,499 bytes).
- versionCode 8, versionName 0.1.7.
- The pulled-back base.apk sha256 is identical (MATCH).

## Results
| Item | Result | Notes |
|---|---|---|
| 2x2 / 2x4 rows (pre-market) | PASS | No company names. Each ticker has a session sub-line: the 2x2 uses a compact icon plus price and %, e.g. "☀ 668.85 -0.08%"; the 2x4 adds the label, e.g. "☀ 盘前 668.85 -0.08%" / "☀ Pre 668.85". IBKR has no pre-market print, so it has no sub-line, its ticker is vertically centered, and there is no — or N/A. 5 whole rows plus a footer on both sizes, in dark zh and light en (widgets-2x2-2x4-premarket-zh-dark-en-light.jpg). |
| 2x2 rounded corners | PASS | Ticker and price are clear of One UI's corners in dark and light. A thin scrollbar shows at the right edge of the 2x2/2x4 (a list scroll indicator, not a clip). |
| 4x4 | PASS | Still shows the company name when there is no session print (IBKR → "Interactive Brokers Group, Inc."), and the session line ("☀ 盘前 668.85 -0.08%") otherwise. |
| Settings: Theme / Language dropdown rows | PASS | "显示与语言 / Display & Language" has two rows with the value and ⇕ on the right, matching Widget refresh interval. Invert is still a switch. Theme → 浅色 (Light) applied instantly to the app and all 5 widgets. Language → English applied instantly to the app and widgets. Both were set back to 跟随系统 / Follow System. Open dropdowns: shots 04, 07, 11, 13, 18. |
| In-app realtime (pre-market) | PASS | Updates every 15.4 s (11.45 / 27.0 / 42.4 / 57.8 s in a 60 s recording). Each update lands in a single frame, touching only the changed price, header and chart. No flicker, no scroll jump, no full redraw. |
| **Idle rendering (carried over from 0.1.6)** | FAIL (perf) | Still about 50 fps continuous rendering with no visible change: 3,263 frames in about 65 s, and about 3,564 CPU ticks/60 s (about 55 % of a core). `uiautomator dump` still fails with "could not get idle state". |
| Widget interval dropdown (1 min, pre-market) | PASS (inexact) | Idle alarms fired at 04:05:32, 04:07:23, 04:09:14, 04:13:53, 04:15:45. That is about 1 m 50 s apart, since Android's inexact window adds up to about 45 s on top of the minute. The 04:09 → 04:13 gap included a roughly 1 minute USB/adb drop. The widget timestamps followed. The final setting is back to 15 分钟. |
| Timezone text | FLAG (unchanged) | The Chinese detail header still reads "周一 04:17 GMT-05:00". English reads "EST". |
| EN wording | minor (unchanged) | The 2x4 footer and list header say "Mon Dec 7 day"; the 4x4 says "Mon Dec 7 trading day". |

Not re-run on 0.1.7, because they already passed on 0.1.6 and nothing changed:
- positions add/edit/clear
- Undo widget refetch
- landscape footer
- Undo snackbar (about 7 s)
- collapsed header
- two-pane and cover
- reorder / Restore Default

## Final state (04:18 ET)
- Theme: Follow System. Language: Follow System (zh).
- Invert off. Widget interval 15 min.
- Default watchlist order VOO, QQQ, IBKR, NVDA, SPCX, AMD, AAPL, GOOG, AMZN, META, TSLA.
- No position. All 5 widgets kept.
- screen_off_timeout 30000, stay_on_while_plugged_in 2, accelerometer_rotation 0, user-rotation d0 lock 0.
- Night mode yes. device_state override reset (physical OPENED).

## One UI / test notes
- About 04:12–04:13 ET, adb lost the device for about 1 minute (USB re-enumerated).
- lastUserActivity at about 04:14 ET, and the app was in the foreground at 04:15, so someone may have touched the phone.
- No PIN was entered.
- accelerometer_rotation was found at 1 at 03:44 ET, though I had not changed it. It is restored to 0, matching the original.
