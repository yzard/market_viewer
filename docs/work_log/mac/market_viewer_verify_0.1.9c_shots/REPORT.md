# market_viewer 0.1.9 (vc10): Galaxy Z Fold 8, Round 9d

Thu Dec 10, 2026, 03:43–04:08 AM ET. All device steps were driven by the local Codex CLI on the MacBook Pro (`/opt/homebrew/bin/codex exec -m gpt-6-astra -s danger-full-access`), running the brief at `~/dev/market_viewer_verify_work/codex9d/BRIEF.md`. I ran no adb commands myself. I checked Codex's claims against its screenshots, UI dumps and logs, and the results below reflect that check.

**Which tool drove the device:** Codex CLI, model gpt-6-astra. Zhuo's agy rule (agy with the neon model first, Codex only when agy is out of quota) arrived at 04:12–04:13 ET, after Codex had already finished the device work at 04:08 ET. So nothing was redone with agy. I also could not find an `agy` binary on the Mac (`which agy`, `~/.local/bin/agy`, `/opt/homebrew/bin/agy`, and a Spotlight search all came back empty).

Codex's own report: `CODEX_REPORT.md` in this folder (Mac: `~/dev/market_viewer_verify_0.1.9c_shots/CODEX_REPORT.md`).

## Install
- The APK was copied from Arch via the `desk` alias to the Mac as `~/dev/market_viewer_verify_work/market-viewer-0.1.9c-vc10-debug.apk`. On the Mac it is 12,958,112 bytes, SHA-256 `0bb3170a11b2ecbc2109c05479471526d6dbd2433566ef731b4d68fe41af732d`, which matches the expected value (apk_mac_sha.txt).
- The phone was connected and unlocked: keyguard not showing, deviceLocked=0, and the screenshot shows Market Viewer. No PIN was entered (device_start.txt, keyguard_window.txt, keyguard_trust.txt, 00-inner-lockcheck.jpg).
- `adb install -r` returned Success (install.txt). The base.apk pulled right after the install, and again at the end, both match: 12,958,112 bytes, `0bb3170a…732d` (installed_apk_sha.txt, final_apk_sha.txt).
- versionCode was 10 / 0.1.9 both before and after the install (version_before.txt, version_after.txt). The previous build on the phone was already vc10, so only the hash identifies this build.
- The phone was physically OPENED (inner display active). The cover screen was tested with a simulated fold, `cmd device_state state 0`, which switched the active display to the cover (10-cover-device-state.txt). The override was reset at the end.

## Results
| # | Item | Cover | Inner | Evidence |
|---|---|---|---|---|
| 1 | 2×2 widget (id 54), at most 5 rows, scrollable | **PASS** | **PASS** | 10-cover-widget-before/after.jpg, 10-inner-widget-before/after.jpg, widget_size_logcat.txt |
| 2 | NVDA 1D chart: fling pages days, hold+drag scrubs | **PASS** (visual note below) | **PASS** (visual note below) | 20-cover-chart-*.jpg/-ui.txt, 20-inner-chart-*.jpg/-ui.txt, 20-*-pager-*.jpg |
| 3 | News in two places, article opens browser, back to app | **PASS** | **PASS** | 30-*-detail-news-*.jpg, 30-*-menu-*.jpg, 30-*-browser*.jpg, 30-*-activity.txt, 30-package-crash-check.txt |
| 4 | Exact alarms | **PARTIAL**: access off, no pending alarm, refresh runs via WorkManager | same (app-wide) | appops_exact.txt, 40-inner-exact-access.jpg/.xml, alarm_dump_*.txt, 40-observed-delivery.txt, 40-refresh-events-et.txt |
| 5 | P&L 持仓明细 table | **PASS** on the feature checks; cleanup "clear sort" not possible (see below) | **PASS** on the feature checks; same cleanup limit | 50-cover-*.jpg/-ui.txt, 50-inner-*.jpg/-ui.txt |
| 6 | Idle CPU/frames | list and P&L measured; detail and detail+news not measured on cover | all 4 measured | idle_*.txt, gfxinfo_*.txt, idle_summary.json |

### Item 1: widget
- Before the swipe, both screens show 5 rows: QQQ, IBKR, NVDA, SPCX, TSLA. After a slow vertical swipe inside the widget, both show 5 rows: TSLA, BTC-USD, AMD, GOOG, AAPL. So the list scrolls to more tickers, and the home-screen page did not change. A thin scrollbar is visible on the right edge of the widget.
- `MVWidgetSize` log: inner `resolved=[257x217->5x40.0dp]`, cover `resolved=[272x234->5x43.5dp]`, `factory … rows=5`. No widget was added, removed or resized.

### Item 2: chart day paging
Both screens, NVDA 1D:
- Start: 今日, page 1/6.
- Fling right (150 ms): 12月9日 周三, page 2/6.
- Fling right again: 12月8日 周二, page 3/6.
- Fling left: 12月9日 周三, page 2/6, back toward today.
- Hold and drag: the crosshair and the "K线 · 12月9日 12:00/12:30" label appear, and the page stays at 2/6 during the hold and after release.
- The ‹ › pager still works: cover 2→1, inner 2→3→2.
- Visual note: while the crosshair is held, its price tag on the right axis overlaps the existing 132.82 price label, on both screens (20-cover-chart-hold.jpg, 20-inner-chart-hold.jpg).
- Some cover shots taken right after a fling show the chart shifted sideways, with a sliver of the neighbouring day's chart at the edge and clipped axis labels (20-cover-chart-swipe-right-1/2.jpg, 20-cover-chart-swipe-left-1.jpg). Later cover shots of the same historical page are aligned normally (20-cover-chart-release.jpg, 20-cover-pager-older-verified.jpg), and the inner screen was aligned. This looks like the page-transition animation caught mid-way, not a lasting layout bug.

### Item 3: news
- At the bottom of the detail screen, 相关新闻 · Yahoo Finance is collapsed by default and expands to article cards, on both screens.
- The ⋯ menu contains 财经新闻 (30-cover-menu-collapsed.jpg, 30-inner-menu-ui.txt). Tapping it opens a news sheet with ticker filter chips.
- Tapping an article from each entry point, on each screen, opened Firefox, the default browser (30-default-browser.txt). The address bar shows finance.yahoo.com article URLs. Back returned to info.zhuoyin.marketviewer/.MainActivity in all four cases (30-*-activity.txt).
- No FATAL EXCEPTION or MarketViewer crash in the captured log (30-package-crash-check.txt).

### Item 4: exact alarms
- `appops get info.zhuoyin.marketviewer SCHEDULE_EXACT_ALARM`: "No operations. Default mode: default". The Android 闹钟和提醒 ("Alarms & reminders") page for Market Viewer shows 允许权限 switched **off** (40-inner-exact-access.xml: checked="false"). So exact-alarm access is **not granted**. Nothing was changed.
- The pending-alarm list has no MarketViewer alarm: u0a524 is missing from "Pending alarms per uid". The marketviewer ALARM records in the dumps are history. The last ones were cancelled at 02:18:57 ET.
- The 15-minute refresh now runs as a WorkManager job, `QuoteWorker`, scheduled with a timing delay and no latest deadline (job_quote_worker_start.txt). The interval was 15 分钟 before and after (00-settings-ui.txt, 90-final-settings-ui.txt).
- Observed cycle, new build:
  - Previous worker success 03:36:58.255 ET, before the install.
  - New-build worker start 03:51:58.283 ET, which is +0.03 s against the nominal time (previous + 15 min, inferred).
  - Widget 54 updateAll 03:52:01.540 ET.
  - Worker SUCCESS 03:52:01.590 ET.
- Earlier worker runs were at 03:04:18, 03:21:47 and 03:36:55 ET (17.5, 15.1 and 15.1 minutes apart).
- Conclusion: the next 15-minute refresh was essentially on time in this one observed cycle. There was no AlarmManager alarm to measure for lateness, and the nominal due time is inferred, so this is not a measured exact-alarm lateness.

### Item 5: P&L 持仓明细
- a) The 编辑列 sheet lists 11 columns: 代码, 持股数量, 均价, 价格, 持仓市值, 当日盈亏, 当日%, YTD盈亏, YTD%, 开仓盈亏, 开仓%. 代码 is gray and locked (已固定) in the editor, and it stays fixed during horizontal scroll on both screens (50-cover-edit.jpg, 50-cover-pnl-scroll.jpg, 50-inner-pnl-scroll.jpg).
- b) The editor hides and shows columns (cover: 均价 hidden; inner: 持股数量 hidden) and reorders them with ↑/↓.
- c) Long-pressing a header and dragging reorders it (cover: 价格 moved after 持股数量; inner: order became 价格, 均价, 持股数量). Long-pressing a divider and dragging resizes the column (cover 持股数量 189→270 px; inner 价格 205→276 px).
- d) Tapping a header sorts ascending, then descending (cover 价格 ↑/↓; inner 均价 ↑/↓), and the rows reorder accordingly.
- e) Persistence: after force-stop and relaunch, the hidden column, order, resized width and sort were all kept on both screens (50-cover-persistence-ui.txt, 50-inner-before-force-stop-ui.txt vs 50-inner-persistence-ui.txt).
- f) Large numbers fit: IBKR 持仓市值 $1,323,948.08 shows in full with no ellipsis. The top-right control is 编辑, and there is no 排序 button.
- g) Labels read YTD盈亏 / YTD% and 开仓盈亏 / 开仓%.
- Codex marked item 5 FAIL overall only because of the cleanup requirement to clear the sort. See below.

## Idle CPU and frames (60 s windows, gfxinfo + /proc ticks, CLK_TCK=100)
| Screen | View | Seconds | Frames | FPS | CPU % of one core |
|---|---|---:|---:|---:|---:|
| cover | list | 61 | 8 | 0.13 | 1.1 |
| cover | P&L | 61 | 8 | 0.13 | 1.9 |
| inner | list | 61 | 11 | 0.18 | 1.6 |
| inner | NVDA detail | 62 | 53 | 0.85 | 2.0 |
| inner | detail + news expanded | 61 | 44 | 0.72 | 3.0 |
| inner | P&L | 61 | 9 | 0.15 | 1.6 |

- The inner detail window jumped from 6 to 53 frames between the 25 s and 35 s samples, then stayed flat.
- In the news window, 36 of the 44 frames came in the first 5 s, and the starting screenshot shows a loading spinner ("更新中…").
- So the higher detail and news numbers look like short bursts (loading or refresh), not continuous redraw. Round 9c reference: 0.15–0.18 fps, 1.1–1.4% CPU.
- Cover detail and detail+news idle windows were not measured.

## Data integrity
- Watchlist before and after: QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT. Unchanged (before_watchlist_order.txt, after_watchlist_order.txt).
- Positions before and after: 持仓 · 2, IBKR 16744 股 · 均价 $11.58, NVDA 6400 股 · 均价 $5.29. Unchanged (before_positions.txt, after_positions.txt, 90-after-inner-positions.jpg). No throwaway position was added.

## Final state (04:04:47 ET)
- P&L table: 恢复默认 restored the default column set, order and widths (代码, 持股数量, 均价, 价格, 持仓市值↓, 当日盈亏, 当日% …) on both screens (50-cover-final-default.jpg, 50-inner-final-default.jpg).
- **Sort was not cleared.** The default layout itself sorts 持仓市值 descending, which was already the state before testing (50-cover-pnl-default-ui.txt). Repeated header taps only alternate ascending and descending; no unsorted state was found (50-*-sort-clear-attempt*-ui.txt). The final state is the app default: 持仓市值 降序排列.
- Widget refresh interval: 15 分钟. Theme and language: 跟随系统.
- Screen settings read back: screen_off_timeout=30000, stay_on_while_plugged_in=2, accelerometer_rotation=0. Device state OPENED (physical), mOverrideState=Optional.empty (final_settings.txt).
- The background logcat was stopped (logcat_stopped.txt).
- Final base.apk hash matches 0bb3170a…732d.

## Bugs and notes
1. The P&L sort cannot be cleared to "unsorted". The default is 持仓市值 descending, and header taps only toggle ascending and descending.
2. The crosshair price tag overlaps the axis price label while held (both screens).
3. Exact-alarm access is off. The 15-min widget refresh is driven by the WorkManager QuoteWorker, and the one observed cycle was on time against an inferred due time.
4. Inner detail and detail+news idle windows had frame bursts (0.85 and 0.72 fps average), probably loading or refresh activity.
5. Cover-only: right after a fling, some shots show the historical-day chart shifted with a sliver of the next page. Later shots are normal, so this is likely the transition animation.

## Best screenshots to send
1. /workspace/market_viewer_verify_019c/10-inner-widget-before.jpg: inner widget, 5 rows (QQQ…TSLA)
2. /workspace/market_viewer_verify_019c/10-inner-widget-after.jpg: inner widget scrolled (TSLA…AAPL), scrollbar
3. /workspace/market_viewer_verify_019c/10-cover-widget-after.jpg: cover widget scrolled, 5 rows
4. /workspace/market_viewer_verify_019c/20-inner-chart-swipe-right-2.jpg: inner, fling to 12月8日, page 3/6
5. /workspace/market_viewer_verify_019c/20-cover-chart-hold.jpg: cover, held crosshair (label overlap)
6. /workspace/market_viewer_verify_019c/30-inner-detail-news-expanded.jpg: detail news expanded
7. /workspace/market_viewer_verify_019c/50-cover-edit.jpg: 编辑列 with 11 columns, 代码 locked
8. /workspace/market_viewer_verify_019c/40-inner-exact-access.jpg: 闹钟和提醒 permission off

Folder contents: JPGs of all shots. The PNGs and the pulled APKs were left on the Mac to keep the copy small. The raw logcat is here as logcat_alarm_run.txt.gz.
