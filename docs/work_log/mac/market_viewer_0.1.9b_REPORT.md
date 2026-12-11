# market_viewer 0.1.9b (final widget layout): Galaxy Z Fold 8, Round 9c
Thu Dec 10, 2026, ~01:21 to 02:10 AM ET (overnight session). Phone unlocked by Zhuo at ~01:26 ET. The PIN was never entered.
From 01:57 ET (Zhuo's new rule), the device steps were run by the local Codex CLI (`codex exec`, gpt-6-astra). Its report is in CODEX_REPORT.md.

## Install
- APK sha256 `0cfbf05a83e6fb42b1612de86f9ef3d9b651eaed82f22d618aa8fc837ced1772`, 12,867,193 bytes. Copied with `desk`, hash checked, then installed with `adb install -r`. The base.apk pulled back after install matched this hash. The final re-pull at 02:19 ET matched too.

## Results
| # | Item | Result |
|---|---|---|
| 1 | Widgets | PARTIAL. Only one market widget is placed (id 54, SmallWidget, 2×2 cells, about 257×217 dp). No 2x4 or 4x4 is on any home page, and I could not add one over adb because the One UI widget picker could not be opened. On the inner screen (03, 09) and the cover (24), the 2×2 shows **7 ticker rows and no footer** (QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD). Each extended-hours quote has a moon icon (overnight, live at ~01:30 ET). BTC-USD has no session line, as expected. The session-% text ends at **x=1002 px on every measured row** (QQQ, IBKR, NVDA, SPCX, TSLA, AMD) just before the sparkline (inner_widget_dump.txt). A sparkline shows on every row. Fonts are readable on the cover screen (24-cover-widgets.jpg). Not verified: 2x4 rows, 4x4 header/footer, sunrise and half-disc icons (no pre- or post-market at this hour), and the 2x2 sparkline at other sizes (resizing did not take). |
| 2 | Exact alarm | `appops SCHEDULE_EXACT_ALARM` returns "No operations / default", so the permission is not granted. Alarms are ELAPSED_WAKEUP and **windowed (inexact)**. One observed alarm was requested for 02:00:15.6 ET and delivered at 02:03:16.98 ET, **181 s late**, at the very end of its 181 s window. Widget 54 redrew ~9 s after that. The next alarm had a 225 s window (requested 02:08:26), but its delivery was not captured because adb dropped. Conclusion: the lost exact-alarm permission delays widget refresh by up to ~3–4 min per cycle. That is acceptable for a 15-min interval but noticeable at 1 min. |
| 3 | News | PASS for the launch half: no news panel on launch (25, 26). FAIL/NA for the second half: scrolling the detail pane fully and checking the menu found no news section or article (29, 30), so the browser check could not run. Codex's re-check at 02:18 ET also found no news section (81-*). |
| 4 | Open refresh / banner | PASS for a normal open. Data was live right away: the footer read "实时 · 更新于 01:42:04", then "更新中…". There was no yellow banner (25, 26, 27). The ≥2 h stale case was not tested (airplane mode was not used). |
| 5 | Chart day paging | PASS. The ‹ pager goes through pages 1/6 to 6/6: today plus 5 earlier trading days (34-day-page-1..5). A horizontal swipe on the chart did NOT change the page (33-chart-swipe-p2..5 stayed on 1/6), so swipe paging fails as tested. The arithmetic for NVDA at 132.82 is correct on all 5 pages: vs Dec 9 at 132.82 gives −0.00 (−0.00%); Dec 8 at 129.86 gives +2.96 (+2.28%); Dec 7 at 130.87 gives +1.95 (+1.49%); Dec 4 at 138.81 gives −5.99 (−4.32%); Dec 3 at 150.57 gives −17.75 (−11.79%). |
| 6 | Menu / positions / P&L | PASS. The menu has 盈亏 / 编辑自选股 / 编辑持仓 / 设置 and **no 立即刷新** (28). I added a throwaway AAPL position of 1 share at $350 (41). Removing AAPL from the watchlist showed the toast "已移除 AAPL · 持仓已保留", and the P&L page still listed AAPL (44). Re-adding AAPL kept its P&L. The P&L page (42) shows the portfolio's 当日 / 年初至今 / 开仓以来 in USD and %, plus per-ticker USD and % columns. For AAPL: −$2.27 (−0.65%) in all three columns, labelled 今日开仓. |
| 7 | Header TZ / keyboard | PASS. The narrow two-pane header shows "周四 01:40 美东时间". In the landscape edit form for AAPL with the keyboard up, 移除 and 保存持仓 both sit at y=810–868, above the keyboard (61, 62). |
| 8 | Idle CPU/frames (60 s windows, by Codex) | PASS. List: 10 frames in 61 s (**0.16 fps**), CPU **1.1%** of one core. NVDA detail: 11 frames (0.18 fps), 1.3%. P&L: 9 frames (0.15 fps), 1.4%. The jank % looks high only because the samples are tiny (9–11 frames). |

## Bugs / notes
- A horizontal swipe on the detail chart does not page through trading days. Only the ‹ › pager works.
- No news section was found in the UI, so the article-to-browser check could not be done.
- The exact-alarm permission is missing and widget alarms are delivered up to ~3–4 min late (windowed).
- Only the 2×2 widget is on the home screen. 2x4 and 4x4 need to be placed by hand to verify them.
- Side effect during item 6: re-adding AAPL appended it to the end of the list, and one drag dropped it again. It was re-added and dragged back. The final order was verified identical to before: QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD, GOOG, AAPL, AMZN, META, VOO, ANT (zhuo_watchlist_order_final.txt).

## Zhuo's data
- Watchlist order recorded before the test (zhuo_watchlist_order.txt) and verified identical afterwards (zhuo_watchlist_order_final.txt).
- IBKR (16744 shares, avg $11.58) and NVDA (6400 shares, avg $5.29) were never edited or removed (35, 41, 72-pnl-ui.txt).

## Final state (Codex cleanup run, 02:17–02:19 ET, after the phone reconnected at 02:16:59)
- The AAPL throwaway position was removed. Positions are now: IBKR 16744 @ $11.58 and NVDA 6400 @ $5.29 (82-final-positions.jpg / -ui.txt). AAPL stays in the watchlist with no position.
- The watchlist order is unchanged: QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT (final_watchlist_order.txt).
- App settings: theme and language are 跟随系统. The widget interval was **5 min before cleanup** and was set to 15 分钟. Invert is reported off from the colour preview; the switch state is not exposed in the UI dump (83-verified-settings.jpg).
- Normal relaunch showed no banner (80-*). No news section in the UI (81-*).
- Read back live by me at 02:20 ET: screen_off_timeout=30000, stay_on_while_plugged_in=2, accelerometer_rotation=0, mOverrideState=Optional.empty. The phone is physically CLOSED.
- The base.apk re-pulled at 02:19 ET has sha256 0cfbf05a…1772, 12,867,193 bytes (final_apk_sha.txt). The one widget (id 54) is kept.
