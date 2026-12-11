# market_viewer v0.1.9: device verification (Galaxy Z Fold 8) — PARTIAL / LOCKED
Thu Dec 10, 2026. Test started ~00:44 AM ET. Phone locked with PIN at ~00:52 AM ET while opening the overflow menu. Polled quietly until ~01:13 AM ET (~25 min). Never entered the PIN. **Status: locked.** Remaining items 3–8 incomplete.

## Install
- APK sha256 `9fbad5a5df306ce00a57a89926cd3c55d5ce83abbe71a90855f64dd3ad3748be` (12,867,873 bytes). versionCode 10, versionName 0.1.9.
- Installed with `adb install -r --user 0` over 0.1.8. Pulled base.apk hash MATCH.
- Note after install: AlarmManager logged "Package info.zhuoyin.marketviewer … lost permission to set exact alarms!"

## Device at start
- Unlocked, physically CLOSED (cover). Later opened via `cmd device_state state 3` (override). At lock, physical CLOSED again with OPENED override (reset on restore attempt).

## Results (what completed before lock)

### 1. Widgets — PASS (quick sanity only; detailed layout deferred per 12:47 steering)
- Cover shot `02-cover-widgets.jpg`: 2×2 (One UI label) renders overnight quotes + sparklines + regular prices; no crash.
- Inner shot `04-inner-widgets.jpg` / `06-inner-widget-before-sleep.jpg`: same, readable. Footer "☾ 夜盘" + "收盘 · 12/9 周三".
- Skipped pixel-x column measurements, resizing, and full 2x2/2x4/4x4 layout review (new APK coming).
- Watchlist at launch was not the old default: QQQ first; includes TSLA, BTC-USD; existing positions shown as "16744股" (IBKR) and "6400股" (NVDA) — treated as Zhuo's real positions, not cleared.

### 2. Widget refresh on screen on — PARTIAL / likely PASS
- `lock_screen_lock_after_timeout=600000` (10 min). Short sleep did NOT require PIN that first time.
- Slept ~75 s (00:49:31–00:50:51 ET) with stay-on temporarily 0; woke with KEYCODE_WAKEUP; keyguard stayed false.
- Overnight quote strings on the widget were unchanged (646.42 / 78.64 / …) — market may not have moved.
- Logcat: marketviewer `AppWidgetHost: updateAppWidgetView` for appWidgetId=54 at **13:51:25** (00:51:25 ET), ~34 s after wake — evidence of a refresh after screen on.
- This widget size has no clock timestamp footer (only 夜盘 / 收盘 date), so "timestamp updates" could not be checked visually.
- A second unintended lock at 00:52 (PIN pad) ended further testing.

### 3. News panel — INCOMPLETE
- Launch shot `08-inner-app-no-news-on-launch.jpg`: opens to watchlist+detail, **no news panel on launch**. PASS for that half.
- Could not reach/tap an article before lock. Black/stale shot `09-inner-list-scrolled-news.jpg` during transition.

### 4. Open refresh / offline banner — INCOMPLETE (partial)
- Normal open showed live overnight data, **no yellow offline/stale banner**. PASS for normal open.
- Airplane / 2h stale not tested.

### 5. Chart day swipe — NOT STARTED
### 6. Menu / positions / P&L — NOT STARTED
- Menu tap at ~00:52 coincided with PIN lock (`10-zh-overflow-menu.jpg` captured the PIN pad, not the menu).

### 7. 0.1.8 nits (header TZ; keyboard vs Save/Remove) — PARTIAL
- Chinese detail header already shows **美东时间** on cover launch and inner detail (`01-cover-launch.jpg`, `08-…`). Narrow two-pane header TZ not specifically re-checked.
- Landscape edit keyboard not tested.

### 8. Idle CPU/frames — NOT STARTED

## Bugs / notes so far
- Exact-alarm permission lost on install (system log).
- Cover launch chart area was still "正在加载夜盘成交…" shortly after open.
- Existing IBKR/NVDA share tags look like real positions — do not clear on restore without Zhuo.

## Restore attempted while locked
- stay_on_while_plugged_in → 2, screen_off_timeout → 30000, accelerometer_rotation → 0, device_state override reset.
- Could not finish app-level restore (language/theme/interval/positions/watchlist) while locked.
- App left installed as 0.1.9. Widgets kept.

## Shots on Mac
`/Users/zyin/dev/market_viewer_verify_0.1.9_shots/` (01–10, REPORT.md). Box copy pending/partial.
