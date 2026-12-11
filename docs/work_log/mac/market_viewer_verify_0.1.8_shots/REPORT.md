# market_viewer v0.1.8: device verification (Galaxy Z Fold 8, SM-F971U1, One UI)
Mon Dec 7, 2026, 05:02–05:23 AM ET (live pre-market). `adb install -r --user 0` over 0.1.7; widgets/settings kept.

## Install
- APK sha256 ba025ee5077a164cd39d25a8545bf892413d4692ee758a1b28c053558bf006ca (12,063,573 bytes), versionCode 9, versionName 0.1.8.
- The pulled-back base.apk sha256 is identical (MATCH).

## 1. Idle redraw: PASS (major fix confirmed on device)
Method: foreground app, `dumpsys gfxinfo reset`, then poll "Total frames rendered" every 5 s for 60 s while live quote polls (~15 s, pre-market) keep running. CPU from /proc/PID/stat (utime+stime) over the same window; this includes adb's own polling overhead, so it is an upper bound.

| Screen | Window | Frames | fps | CPU (% of one core) |
|---|---|---|---|---|
| Inner two-pane landscape (watchlist + NVDA detail both live) | 60 s | 9 | 0.15 | 1.3 % |
| Cover, single-pane **watchlist** | 61 s | 6 | 0.10 | 1.0 % |
| Cover, single-pane **NVDA detail** | 62 s | 10 | 0.16 | 1.0 % |
| *0.1.7 baseline (same device)* | ~65 s | 3,263 | ~50 | ~55 % (35-40 % on 0.1.6) |

- Frames arrive only in short bursts of 1-3 at about 15-30 s intervals, which are the quote polls. Between polls the count stays flat (0 frames).
- `top` shows 0.0 % for the process at the end of each window.
- **uiautomator can read the screen again.** `uiautomator dump` succeeded on the watchlist, the detail, the two-pane layout and the cover display, with no "could not get idle state". It worked immediately after install. One failed dump happened while the app was still in a close/launcher transition, and it worked on retry.
- Evidence: idle_*.txt (per-5 s frame counts + CPU), gfxinfo_*.txt (full dumpsys gfxinfo), uiautomator_*_dump.txt (the dumped screen text).
- The first 40 s run was discarded because the app had lost focus (the launcher was on top).

## 2. Pre-market state: PASS
- Monitored the list every ~8 s for 2 min (premarket_stability_zh.txt; 14 samples, 05:12–05:14 ET): the same 7 rows visible, 9 "盘前" tags, 0 "暂无夜盘成交" and 0 "夜盘" sub-lines. No flip-flopping and no list jumping. The main price stays at the regular close (NVDA 138.81) with the pre-market print as a sub-line.
- All 11 tickers already had a pre-market print by 05:08, so the "盘前 · 等待报价" state could not be observed.

## 3. Timezone: PASS, with one nit
- Chinese detail header: "12月7日 周一交易日 · 周一 05:12 美东时间"; cover list header "… 05:08 美东时间". Charts show 美东. No GMT-05:00 anywhere.
- English detail: "Mon Dec 7 trading day · Mon 5:19 AM EST".
- Nit: the compact two-pane list header shows no zone in either language ("12/7 周一交易日 · 周一 05:12" / "Mon Dec 7 trading day · Mon 5:19 AM"). That is only a space issue.

## 4. Edit Watchlist polling: PASS
- Edit Watchlist stayed open for 2 min (05:14:45–05:16:45) with the detail pane showing: the footer stayed "实时 · 更新于 hh:mm:ss" and the timestamp advanced every ~15 s (05:14:41, :57, 05:15:12, :28, :44, :59, 05:16:15, :30). The price moved (134.07 → 133.94 → 134.05). Never "行情延迟 · 重试中". See edit_watchlist_footer_monitor.txt and shots 09/10.

## 5. Copy: PASS
- List headers: "周一交易日" and "Mon Dec 7 trading day".
- Widgets: 4x4 footer "12月7日 周一交易日" / "Mon Dec 7 trading day". 2x4 footer "12月7日 周一交易日 · 收盘 · 12月4日 周五" / "Mon Dec 7 trading day · Close · Fri Dec 4". 2x2 shows session icon + "盘前" and "收盘·12/4 周五". "Mon Dec 7 day" is gone.

## 6. Position form with keyboard (landscape): PASS (tight)
- With the keyboard up, "Save Position" is visible and tappable: bounds y 931–989 against a keyboard top at about y 985 (shots 17/18/20), so its label is fully visible and only the last ~4 px of the button sit under the keyboard. I tapped it with the keyboard still open and the position saved (10 sh @120, "10 sh" tag, MY POSITION "Incl. Pre-Market").
- The edit form behaves the same way. Remove Position then asks for confirmation, and the position and tag were cleared (shots 19-22).
- Nit: Save sits flush against the keyboard top, with its bottom edge slightly clipped. Anything below Save in the edit form (Remove Position) is hidden while the keyboard is open; dismiss the keyboard first.

## Regression
- Widgets still show session price + % on the 2x2/2x4 (compact icon + price; 4x4 has the label), with 5 whole rows and no clipping at One UI's corners. The 2x4 footer is intact.
- Settings still show Theme/Language dropdown rows. Language → English applied instantly to the app and widgets, then back to Follow System (shots 12/13/23). Theme stayed Follow System.
- Cover (closed) single-pane list/detail work. Reopened inner two-pane is fine.

## One UI / device notes
- `wm user-rotation -d 0` reported "free" after launching the app (Zhuo's reconnect earlier had reset it); I re-locked 0 on d0.
- screencap occasionally returns a stale/ghost frame right after a task transition (shot 14 needed a retake after 3 s).
- A launcher home-page change put the Home screen on page 3 at one point (not caused by the app), and I swiped to the widget page.
- No PIN was needed; the phone was never locked.

## Final state (05:22 ET)
- Theme Follow System; language Follow System (zh). Invert off. Widget interval 15 min.
- Watchlist in default order (VOO, QQQ, IBKR, NVDA, SPCX, AMD, AAPL, …). NVDA position cleared. All widgets kept (5).
- screen_off_timeout 30000, stay_on_while_plugged_in 2, accelerometer_rotation 0, user-rotation d0 lock 0, night mode yes, device_state override cleared (physically open).
