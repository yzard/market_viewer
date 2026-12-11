# MarketViewer 0.1.9 / vc10 — Round 9d device retest

Test date: **December 10, 2026, America/New_York (EST)**. Device work ended at **04:04:47 EST**. All times discussed below are ET. Original Android logs, UI date strings, and screenshot status bars retain the phone’s UTC+8 clock; subtract 13 hours. Sources: [device_start.txt](device_start.txt), [40-clock-reference.txt](40-clock-reference.txt), [final_settings.txt](final_settings.txt).

**Outcome:** both displays were exercised; watchlist and real positions are intact; installation and final APK verification passed. Widget scrolling, chart paging/scrubbing, news/browser return, and P&L editing/persistence worked. **P&L sort clearing failed:** the UI only alternated ascending/descending; final columns/widths were restored, with the app’s default market-value descending sort remaining. Exact-alarm access is off, and the observed 15-minute refresh used WorkManager, so an exact-alarm lateness result cannot be claimed. Evidence is detailed below.

## Start and installation

- `RFGL80ME0WA` was listed as `device` (SM_F971U1). Keyguard was not showing, user 0 had `deviceLocked=0`, and the screenshot showed MarketViewer. No PIN entry was performed. [device_start.txt](device_start.txt), [keyguard_window.txt](keyguard_window.txt), [keyguard_trust.txt](keyguard_trust.txt), [00-inner-lockcheck.jpg](00-inner-lockcheck.jpg).
- Physical/base state was OPENED, inner display active, no override. Simulated CLOSED switched to the cover display after a transition: the first cover capture was black; a later cover capture was active and the inner capture was black. Inner was subsequently restored for testing. [device_state_start.txt](device_state_start.txt), [10-cover-device-state.txt](10-cover-device-state.txt), [10-cover-active-check.jpg](10-cover-active-check.jpg), [10-cover-widget-before.jpg](10-cover-widget-before.jpg), [10-inner-under-closed-override.jpg](10-inner-under-closed-override.jpg).
- Before settings, in order: screen timeout **30000**, plugged-in stay-awake **2**, rotation **0**, override empty. [before_settings.txt](before_settings.txt).
- Mac APK **12,958,112 bytes**, SHA-256 **0bb3170a11b2ecbc2109c05479471526d6dbd2433566ef731b4d68fe41af732d**. `adb install -r` returned Success. Pulled installed APK matched both size and hash. Installed version was already **10 / 0.1.9** before this replacement and remained **10 / 0.1.9** afterward; version alone therefore does not identify this build, but the hash does. [apk_mac_sha.txt](apk_mac_sha.txt), [install.txt](install.txt), [installed_apk_sha.txt](installed_apk_sha.txt), [version_before.txt](version_before.txt), [version_after.txt](version_after.txt).

## Results

PASS means the described functional check or measurement completed with evidence; it is not a blanket performance certification. PARTIAL identifies a missing or inapplicable requested observation.

| Item | Cover result | Inner result | Evidence files |
|---|---|---|---|
| 1 — existing 2×2 widget id 54 | **PASS** — 5 rows; scrolls to additional tickers | **PASS** — 5 rows; scrolls to additional tickers | [10-cover-widget-before.jpg](10-cover-widget-before.jpg), [10-cover-widget-after.jpg](10-cover-widget-after.jpg), [10-inner-widget-before.jpg](10-inner-widget-before.jpg), [10-inner-widget-after.jpg](10-inner-widget-after.jpg), corresponding `*-ui.txt`, [widget_size_logcat.txt](widget_size_logcat.txt), [widgets_dump.txt](widgets_dump.txt) |
| 2 — NVDA 1D gestures and pager | **PASS**, with crosshair-label overlap noted below | **PASS**, with same visual issue | `20-cover-chart-*-ui.txt`, `20-inner-chart-*-ui.txt`, [20-cover-chart-hold.jpg](20-cover-chart-hold.jpg), [20-inner-chart-hold.jpg](20-inner-chart-hold.jpg), `20-cover-pager-*-verified-ui.txt`, `20-inner-pager-*-ui.txt` |
| 3 — news and browser return | **PASS** | **PASS** | [30-cover-detail-news-collapsed.jpg](30-cover-detail-news-collapsed.jpg), [30-cover-detail-news-expanded.jpg](30-cover-detail-news-expanded.jpg), [30-cover-menu-collapsed.jpg](30-cover-menu-collapsed.jpg), [30-cover-menu-news-expanded.jpg](30-cover-menu-news-expanded.jpg), corresponding inner shots and `30-*-activity.txt`, [30-package-crash-check.txt](30-package-crash-check.txt) |
| 4 — exact alarms / 15-minute refresh | **PARTIAL** — worker refresh observed; no current alarm to time | **PARTIAL** — same app-wide scheduler/access state | [appops_exact.txt](appops_exact.txt), [40-inner-exact-access.jpg](40-inner-exact-access.jpg), [40-inner-exact-access.xml](40-inner-exact-access.xml), [40-observed-delivery.txt](40-observed-delivery.txt), [job_quote_worker_start.txt](job_quote_worker_start.txt), `alarm_dump_*.txt` |
| 5 — P&L table, persistence, reset | **FAIL** overall: functional checks pass, but sort cannot be cleared | **FAIL** overall: same cleanup failure | `50-cover-*`, `50-inner-*`; specifically `*-persistence-ui.txt`, `*-divider-resize-ui.txt`, `*-sort-clear-attempt*-ui.txt`, and `*-final-default-ui.txt` |
| 6 — idle CPU/frames | **PASS** for list and P&L; detail/news **NOT TESTED** (optional cover windows) | **PASS** — all four windows measured | [idle_summary.json](idle_summary.json), `idle_<screen>_<view>.txt`, `gfxinfo_<screen>_<view>.txt`, `60-<screen>-<view>.jpg` |

### Widget

Both before shots show QQQ, IBKR, NVDA, SPCX, TSLA. Both after shots show TSLA, BTC-USD, AMD, GOOG, AAPL, with a scrollbar at the right. The launcher page remained in place. No widget was added, removed, or resized. The logged launcher sizes were **257×217 dp → 5×40 dp rows** on inner and **272×234 dp → 5×43.5 dp rows** on cover. [10-inner-home-ui.txt](10-inner-home-ui.txt), [10-inner-widget-after-ui.txt](10-inner-widget-after-ui.txt), [10-cover-home-ui.txt](10-cover-home-ui.txt), [10-cover-widget-after-ui.txt](10-cover-widget-after-ui.txt), [widget_size_logcat.txt](widget_size_logcat.txt), [test_actions.txt](test_actions.txt).

### Chart

On each display: start **December 10, page 1/6** → right fling **December 9, page 2/6** → right fling **December 8, page 3/6** → left fling **December 9, page 2/6**. Fling duration was 150 ms. A held pointer moved the crosshair and changed the displayed OHLC/time while staying on December 9/page 2; screenshots were taken before UP, with release dumps confirming the page. Pager buttons were also verified: cover 1→2→1, inner 2→3→2. [test_actions.txt](test_actions.txt), `20-*-chart-start-ui.txt`, `20-*-chart-swipe-*-ui.txt`, `20-*-chart-release-ui.txt`, [20-cover-chart-hold.jpg](20-cover-chart-hold.jpg), [20-inner-chart-hold.jpg](20-inner-chart-hold.jpg), `20-cover-pager-*-verified-ui.txt`, `20-inner-pager-*-ui.txt`.

The early cover pager attempts missed because historical-page arrow coordinates differ from the “today” coordinates. They are retained as evidence but are not counted as failures; the later `verified` captures demonstrate the actual behavior. [test_actions.txt](test_actions.txt).

### News

Detail news was collapsed by default on both screens and expanded to article cards. The More menu contains 财经新闻; its articles are hidden until that menu entry is selected, then it opens a sheet directly (there is no second collapsed accordion inside the sheet). An article from each of the two entry points was opened on each screen. Firefox is the resolved default browser; the activity records show Firefox foreground and then MarketViewer foreground after Back. No FATAL EXCEPTION or MarketViewer AndroidRuntime/Process match was found in the captured log. [30-default-browser.txt](30-default-browser.txt), `30-*-detail-news-*.jpg`, `30-*-menu-collapsed*.jpg`, `30-*-menu-news-expanded.jpg`, `30-*-browser-activity.txt`, `30-*-return-activity.txt`, [30-package-crash-check.txt](30-package-crash-check.txt).

### P&L details

- The editor lists **11 columns**: 代码, 持股数量, 均价, 价格, 持仓市值, 当日盈亏, 当日%, YTD盈亏, YTD%, 开仓盈亏, 开仓%. Code is gray/locked in the editor and fixed during horizontal scrolling. [50-cover-edit.jpg](50-cover-edit.jpg), [50-cover-edit-ui.txt](50-cover-edit-ui.txt), [50-inner-edit.jpg](50-inner-edit.jpg), [50-inner-edit-ui.txt](50-inner-edit-ui.txt), `50-*-pnl-scroll.jpg`, corresponding UI dumps.
- Cover: average cost was hidden; arrow controls reordered columns; a held header drag moved price after quantity; divider drag widened quantity from **189 to 270 px**. Price sorted ascending then descending. Hidden average cost, order, width, and descending price sort survived force-stop/relaunch. [50-cover-edit-modified-ui.txt](50-cover-edit-modified-ui.txt), [50-cover-edit-reordered-ui.txt](50-cover-edit-reordered-ui.txt), [50-cover-header-drag-ui.txt](50-cover-header-drag-ui.txt), [50-cover-divider-resize-ui.txt](50-cover-divider-resize-ui.txt), `50-cover-sort-*-ui.txt`, [50-cover-persistence-ui.txt](50-cover-persistence-ui.txt).
- Inner: average cost was shown again; arrow reorder and held-header drag changed order; divider drag widened price from **205 to 276 px**. Average cost sorted ascending then descending; quantity was hidden. Visibility, order, resized price, and descending average-cost sort survived force-stop/relaunch. [50-inner-edit-modified-ui.txt](50-inner-edit-modified-ui.txt), [50-inner-pnl-modified-ui.txt](50-inner-pnl-modified-ui.txt), [50-inner-header-drag-ui.txt](50-inner-header-drag-ui.txt), [50-inner-divider-resize-ui.txt](50-inner-divider-resize-ui.txt), `50-inner-sort-*-ui.txt`, [50-inner-before-force-stop-ui.txt](50-inner-before-force-stop-ui.txt), [50-inner-persistence-ui.txt](50-inner-persistence-ui.txt).
- Large fully visible market-value cells fit, including IBKR **$1,323,948.08** during testing; the font shrinks relative to shorter neighboring values without ellipsis. Columns partly outside the horizontal viewport are naturally cut off and were examined by scrolling. The top-right control is 编辑, not 排序. [50-cover-pnl-default.jpg](50-cover-pnl-default.jpg), [50-cover-persistence.jpg](50-cover-persistence.jpg), [50-inner-pnl-start.jpg](50-inner-pnl-start.jpg), [50-inner-persistence.jpg](50-inner-persistence.jpg).
- After all P&L tests and idle windows, 恢复默认 restored column visibility/order/widths. **It also selected market-value descending sort. Repeated taps only alternated ascending/descending**, so no unsorted final state was achievable through the inspected UI. Final state is default layout, market value descending. [50-inner-editor-reset-ui.txt](50-inner-editor-reset-ui.txt), `50-inner-sort-clear-attempt1..5-ui.txt`, `50-cover-sort-clear-attempt1..3-ui.txt`, [50-inner-final-default-ui.txt](50-inner-final-default-ui.txt), [50-cover-final-default-ui.txt](50-cover-final-default-ui.txt).

## Exact alarms and observed refresh timing

Exact-alarm special access is **not granted**: the Android “Alarms and reminders” switch is off (`checked=false`). `appops get` returned “No operations / Default mode: default”; the manifest requests SCHEDULE_EXACT_ALARM. No access toggle was changed. [appops_exact.txt](appops_exact.txt), [appops_exact_uid.txt](appops_exact_uid.txt), [package_exact.txt](package_exact.txt), [40-inner-exact-access.jpg](40-inner-exact-access.jpg), [40-inner-exact-access.xml](40-inner-exact-access.xml).

At the unchanged **15-minute** setting, captured pending-alarm sections contain no MarketViewer alarm. JobScheduler instead contains `QuoteWorker` with a timing-delay constraint and no latest deadline. Therefore a current AlarmManager type, window length, `origWhen`, `whenElapsed`, and `maxWhenElapsed` are **not applicable/unavailable**; this run must not be described as proving exact alarm delivery. [00-settings-ui.txt](00-settings-ui.txt), [90-final-settings-ui.txt](90-final-settings-ui.txt), [alarm_dump_start.txt](alarm_dump_start.txt), [alarm_dump_running.txt](alarm_dump_running.txt), [alarm_dump_after_relaunch.txt](alarm_dump_after_relaunch.txt), [alarm_dump_inner.txt](alarm_dump_inner.txt), [alarm_dump_final.txt](alarm_dump_final.txt), [job_quote_worker_start.txt](job_quote_worker_start.txt).

A refresh was captured during the other checks, so no extra 20-minute wait was necessary:

| Event | ET | Timing interpretation |
|---|---|---|
| Previous worker completion (buffered, before installation) | Dec 10 03:36:58.255 | Baseline for nominal 15-minute recurrence |
| Nominal next eligibility | Dec 10 03:51:58.255 | **Inferred** as previous completion + 15 min, not a captured alarm timestamp |
| New-build QuoteWorker start, PID 15836 | Dec 10 03:51:58.283 | **+0.028 s** against inferred nominal eligibility |
| Widget 54 `updateAll` | Dec 10 03:52:01.540 | **+3.285 s** against nominal; **3.257 s** after worker start |
| Worker SUCCESS | Dec 10 03:52:01.590 | Worker completed |

Sources: [40-observed-delivery.txt](40-observed-delivery.txt), [40-refresh-events-et.txt](40-refresh-events-et.txt), [logcat_alarm_run.txt](logcat_alarm_run.txt). This is an observed worker/widget-update latency with an inferred due time, **not measured alarm lateness**. A pre-delivery scheduler snapshot for that cycle was not captured. The app was foreground during this delivery; the widget update log establishes update generation, not a separately timed visible launcher repaint.

Older alarm history contains windowed `ELAPSED_WAKEUP` records. For example, `OW=3009990988`, recorded `elapsed=3009691005`, `WL=224987 ms` derives to requested due **02:11:43.574 ET** and window end **02:15:28.561 ET**, at a record time of **02:06:43.591 ET**. These are pre-install history and cannot be attributed to this build/current 15-minute setting. Delivery history is retained with ET conversion. [40-historical-example.txt](40-historical-example.txt), [40-historical-alarms-et.txt](40-historical-alarms-et.txt), [alarm_dump_start.txt](alarm_dump_start.txt).

## Idle CPU and frames

Method: provided helper copied into this folder with only its `D=` corrected; gfxinfo reset followed by `/proc/<pid>/stat` user+system tick deltas, `CLK_TCK=100`, nominal 60-second untouched foreground windows. Actual elapsed times are 61–62 seconds due to sampling overhead. FPS = frames / elapsed seconds; CPU is percent of one core. Inner list/detail are the app’s two-pane layout, not isolated single-pane screens. [idle_019b.sh](idle_019b.sh), [idle_summary.json](idle_summary.json), [60-inner-list.jpg](60-inner-list.jpg), [60-inner-detail.jpg](60-inner-detail.jpg).

| Screen | View | Seconds | Frames | FPS | CPU % | Evidence |
|---|---|---:|---:|---:|---:|---|
| cover | list | 61 | 8 | 0.131 | 1.1 | [idle_cover_list.txt](idle_cover_list.txt), [gfxinfo_cover_list.txt](gfxinfo_cover_list.txt), [60-cover-list.jpg](60-cover-list.jpg) |
| cover | pnl | 61 | 8 | 0.131 | 1.9 | [idle_cover_pnl.txt](idle_cover_pnl.txt), [gfxinfo_cover_pnl.txt](gfxinfo_cover_pnl.txt), [60-cover-pnl.jpg](60-cover-pnl.jpg) |
| inner | detail | 62 | 53 | 0.855 | 2.0 | [idle_inner_detail.txt](idle_inner_detail.txt), [gfxinfo_inner_detail.txt](gfxinfo_inner_detail.txt), [60-inner-detail.jpg](60-inner-detail.jpg) |
| inner | list | 61 | 11 | 0.180 | 1.6 | [idle_inner_list.txt](idle_inner_list.txt), [gfxinfo_inner_list.txt](gfxinfo_inner_list.txt), [60-inner-list.jpg](60-inner-list.jpg) |
| inner | news | 61 | 44 | 0.721 | 3.0 | [idle_inner_news.txt](idle_inner_news.txt), [gfxinfo_inner_news.txt](gfxinfo_inner_news.txt), [60-inner-news.jpg](60-inner-news.jpg) |
| inner | pnl | 61 | 9 | 0.148 | 1.6 | [idle_inner_pnl.txt](idle_inner_pnl.txt), [gfxinfo_inner_pnl.txt](gfxinfo_inner_pnl.txt), [60-inner-pnl.jpg](60-inner-pnl.jpg) |

Inner detail had a burst from 6 to 53 frames between the 25- and 35-second samples. Expanded news rendered 36 of its 44 frames in the first five seconds; its starting screenshot shows a loading spinner. These are retained as measured rather than treated as steady-state estimates. They exceed the user-supplied Round 9c detail reference (0.18 fps / 1.3% CPU), but one window with network/loading activity is insufficient to establish a sustained regression. Inner P&L was 0.148 fps / 1.6% versus the supplied 0.15 fps / 1.4% reference. [idle_inner_detail.txt](idle_inner_detail.txt), [idle_inner_news.txt](idle_inner_news.txt), [60-inner-news.jpg](60-inner-news.jpg), [idle_inner_pnl.txt](idle_inner_pnl.txt). Cover detail/news windows were not taken; cover list/P&L satisfy the requested minimum.

## Data integrity and final state

Before and after order is exactly:

`QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT`

Before and after positions are exactly **IBKR 16,744 shares @ $11.58** and **NVDA 6,400 shares @ $5.29**, two positions total. No throwaway position was added. [before_watchlist_order.txt](before_watchlist_order.txt), [after_watchlist_order.txt](after_watchlist_order.txt), [before_positions.txt](before_positions.txt), [after_positions.txt](after_positions.txt), [install_data_comparison.txt](install_data_comparison.txt), `00-before-inner-*`, `90-after-inner-*`, [test_actions.txt](test_actions.txt).

- Widget refresh interval remains **15 分钟**. [90-final-settings-ui.txt](90-final-settings-ui.txt), [90-inner-widget-interval.jpg](90-inner-widget-interval.jpg).
- Timeout **30000**, plugged-in stay-awake **2**, accelerometer rotation **0**. `svc power stayon false` was issued before restoring the global value to 2. Device state is OPENED; `mOverrideState=Optional.empty`. [final_settings.txt](final_settings.txt).
- P&L default layout restored on both displays; default descending market-value sort remains because clearing was unavailable. This is the one incomplete cleanup requirement. [50-cover-final-default.jpg](50-cover-final-default.jpg), [50-inner-final-default.jpg](50-inner-final-default.jpg), corresponding UI dumps.
- Final pulled APK is **12,958,112 bytes** with the same expected SHA-256. [final_apk_sha.txt](final_apk_sha.txt), [final_installed_path.txt](final_installed_path.txt).
- Session-owned logcat PID 22427 was stopped; its command session exited 143 after termination. [logcat_stopped.txt](logcat_stopped.txt).

## Bugs and limitations

1. **Cannot clear P&L sorting (both displays).** 恢复默认 applies market-value descending; repeated taps toggle ascending/descending only. No unsorted option appeared in the editor. Reproduction and final retained state: `50-*-sort-clear-attempt*-ui.txt`, [50-inner-editor-reset-ui.txt](50-inner-editor-reset-ui.txt), [50-cover-final-default-ui.txt](50-cover-final-default-ui.txt), [50-inner-final-default-ui.txt](50-inner-final-default-ui.txt).
2. **Crosshair price labels overlap near the right price axis (both displays).** The held crosshair label overlaps the existing price/reference label when their values are close. OHLC/time above the chart remain readable and paging does not change. [20-cover-chart-hold.jpg](20-cover-chart-hold.jpg), [20-inner-chart-hold.jpg](20-inner-chart-hold.jpg).
3. **Exact-alarm timing remains unverified at this interval.** Special access is off; current delivery is a worker, and its nominal due time is inferred. This is an evidence/coverage limitation, not proof of an alarm implementation defect. [40-inner-exact-access.xml](40-inner-exact-access.xml), [40-observed-delivery.txt](40-observed-delivery.txt).
4. **Higher detail/news rendering in the measured windows** is an observation to investigate, not a confirmed continuous-idle regression. [idle_inner_detail.txt](idle_inner_detail.txt), [idle_inner_news.txt](idle_inner_news.txt).

## Eight useful screenshots

1. [10-cover-widget-after.jpg](10-cover-widget-after.jpg) — five rows and additional tickers after scrolling.
2. [10-inner-widget-after.jpg](10-inner-widget-after.jpg) — same widget behavior on inner display.
3. [20-cover-chart-hold.jpg](20-cover-chart-hold.jpg) — held crosshair, historical date, label overlap.
4. [20-inner-chart-hold.jpg](20-inner-chart-hold.jpg) — inner crosshair and two-pane layout.
5. [30-inner-detail-news-expanded.jpg](30-inner-detail-news-expanded.jpg) — expanded news inside detail.
6. [50-cover-edit.jpg](50-cover-edit.jpg) — 11 columns and gray locked code control.
7. [50-inner-final-default.jpg](50-inner-final-default.jpg) — restored columns and remaining default sort.
8. [40-inner-exact-access.jpg](40-inner-exact-access.jpg) — exact-alarm permission off.

## Files created

All PNG captures have adjacent JPEGs created with `sips -s format jpeg -s formatOptions 70 -Z 1600`. UI dumps accompany key screenshots; the raw XML for exact-alarm access also preserves its switch state. The list below is the complete folder inventory, including this report. [file_inventory.txt](file_inventory.txt).

```text
00-after-inner-list-top-ui.txt
00-after-inner-list-ui.txt
00-after-positions.txt
00-before-inner-list-bottom-ui.txt
00-before-inner-list-bottom.jpg
00-before-inner-list-bottom.png
00-before-inner-list-top.jpg
00-before-inner-list-top.png
00-before-inner-list-ui.txt
00-before-inner-positions.jpg
00-before-inner-positions.png
00-cover-lockcheck.jpg
00-cover-lockcheck.png
00-inner-lockcheck.jpg
00-inner-lockcheck.png
00-inner-settings.jpg
00-inner-settings.png
00-settings-ui.txt
10-cover-active-check.jpg
10-cover-active-check.png
10-cover-device-state.txt
10-cover-home-ui.txt
10-cover-widget-after-ui.txt
10-cover-widget-after.jpg
10-cover-widget-after.png
10-cover-widget-before.jpg
10-cover-widget-before.png
10-inner-home-ui.txt
10-inner-under-closed-override.jpg
10-inner-under-closed-override.png
10-inner-widget-after-ui.txt
10-inner-widget-after.jpg
10-inner-widget-after.png
10-inner-widget-before.jpg
10-inner-widget-before.png
10-lockcheck.txt
20-cover-chart-hold.jpg
20-cover-chart-hold.png
20-cover-chart-pager-newer-ui.txt
20-cover-chart-pager-older-ui.txt
20-cover-chart-pager-older.jpg
20-cover-chart-pager-older.png
20-cover-chart-release-ui.txt
20-cover-chart-release.jpg
20-cover-chart-release.png
20-cover-chart-start-ui.txt
20-cover-chart-start.jpg
20-cover-chart-start.png
20-cover-chart-swipe-left-1-ui.txt
20-cover-chart-swipe-left-1.jpg
20-cover-chart-swipe-left-1.png
20-cover-chart-swipe-right-1-ui.txt
20-cover-chart-swipe-right-1.jpg
20-cover-chart-swipe-right-1.png
20-cover-chart-swipe-right-2-ui.txt
20-cover-chart-swipe-right-2.jpg
20-cover-chart-swipe-right-2.png
20-cover-list-return-ui.txt
20-cover-list-ui.txt
20-cover-pager-newer-verified-ui.txt
20-cover-pager-newer-verified.jpg
20-cover-pager-newer-verified.png
20-cover-pager-older-verified-ui.txt
20-cover-pager-older-verified.jpg
20-cover-pager-older-verified.png
20-inner-chart-hold.jpg
20-inner-chart-hold.png
20-inner-chart-release-ui.txt
20-inner-chart-release.jpg
20-inner-chart-release.png
20-inner-chart-start-ui.txt
20-inner-chart-start.jpg
20-inner-chart-start.png
20-inner-chart-swipe-left-1-ui.txt
20-inner-chart-swipe-left-1.jpg
20-inner-chart-swipe-left-1.png
20-inner-chart-swipe-right-1-ui.txt
20-inner-chart-swipe-right-1.jpg
20-inner-chart-swipe-right-1.png
20-inner-chart-swipe-right-2-ui.txt
20-inner-chart-swipe-right-2.jpg
20-inner-chart-swipe-right-2.png
20-inner-pager-newer-ui.txt
20-inner-pager-newer.jpg
20-inner-pager-newer.png
20-inner-pager-older-ui.txt
20-inner-pager-older.jpg
20-inner-pager-older.png
30-cover-detail-bottom-ui.txt
30-cover-detail-browser-activity.txt
30-cover-detail-browser.jpg
30-cover-detail-browser.png
30-cover-detail-news-collapsed.jpg
30-cover-detail-news-collapsed.png
30-cover-detail-news-expanded-ui.txt
30-cover-detail-news-expanded.jpg
30-cover-detail-news-expanded.png
30-cover-detail-return-activity.txt
30-cover-menu-browser-activity.txt
30-cover-menu-browser.jpg
30-cover-menu-browser.png
30-cover-menu-collapsed-ui.txt
30-cover-menu-collapsed.jpg
30-cover-menu-collapsed.png
30-cover-menu-news-expanded-ui.txt
30-cover-menu-news-expanded.jpg
30-cover-menu-news-expanded.png
30-cover-menu-return-activity.txt
30-cover-menu-ui.txt
30-crash-check.txt
30-default-browser.txt
30-inner-detail-browser-activity.txt
30-inner-detail-browser.jpg
30-inner-detail-browser.png
30-inner-detail-news-collapsed-ui.txt
30-inner-detail-news-collapsed.jpg
30-inner-detail-news-collapsed.png
30-inner-detail-news-expanded-ui.txt
30-inner-detail-news-expanded.jpg
30-inner-detail-news-expanded.png
30-inner-detail-return-activity.txt
30-inner-menu-browser-activity.txt
30-inner-menu-browser.jpg
30-inner-menu-browser.png
30-inner-menu-news-collapsed.jpg
30-inner-menu-news-collapsed.png
30-inner-menu-news-expanded-ui.txt
30-inner-menu-news-expanded.jpg
30-inner-menu-news-expanded.png
30-inner-menu-return-activity.txt
30-inner-menu-ui.txt
30-inner-return-ui.txt
30-package-crash-check.txt
40-clock-reference.txt
40-historical-alarms-et.txt
40-historical-example.txt
40-inner-exact-access-ui.txt
40-inner-exact-access.jpg
40-inner-exact-access.png
40-inner-exact-access.xml
40-observed-delivery.txt
40-refresh-events-et.txt
40-refresh-events.txt
50-cover-divider-resize-ui.txt
50-cover-divider-resize.jpg
50-cover-divider-resize.png
50-cover-edit-before-reorder-ui.txt
50-cover-edit-modified-ui.txt
50-cover-edit-reordered-ui.txt
50-cover-edit-ui.txt
50-cover-edit.jpg
50-cover-edit.png
50-cover-final-default-ui.txt
50-cover-final-default.jpg
50-cover-final-default.png
50-cover-header-drag-ui.txt
50-cover-header-drag.jpg
50-cover-header-drag.png
50-cover-persistence-ui.txt
50-cover-persistence.jpg
50-cover-persistence.png
50-cover-pnl-default-ui.txt
50-cover-pnl-default.jpg
50-cover-pnl-default.png
50-cover-pnl-modified-ui.txt
50-cover-pnl-modified.jpg
50-cover-pnl-modified.png
50-cover-pnl-reordered-ui.txt
50-cover-pnl-scroll-ui.txt
50-cover-pnl-scroll.jpg
50-cover-pnl-scroll.png
50-cover-relaunch-ui.txt
50-cover-sort-clear-attempt1-ui.txt
50-cover-sort-clear-attempt2-ui.txt
50-cover-sort-clear-attempt3-ui.txt
50-cover-sort-first-ui.txt
50-cover-sort-first.jpg
50-cover-sort-first.png
50-cover-sort-second-ui.txt
50-cover-sort-second.jpg
50-cover-sort-second.png
50-inner-before-force-stop-ui.txt
50-inner-before-reset-ui.txt
50-inner-divider-resize-ui.txt
50-inner-divider-resize.jpg
50-inner-divider-resize.png
50-inner-edit-modified-ui.txt
50-inner-edit-pre-persistence-ui.txt
50-inner-edit-ui.txt
50-inner-edit.jpg
50-inner-edit.png
50-inner-editor-reset-ui.txt
50-inner-editor-reset.jpg
50-inner-editor-reset.png
50-inner-final-default-ui.txt
50-inner-final-default.jpg
50-inner-final-default.png
50-inner-final-editor-ui.txt
50-inner-header-drag-ui.txt
50-inner-header-drag.jpg
50-inner-header-drag.png
50-inner-persistence-ui.txt
50-inner-persistence.jpg
50-inner-persistence.png
50-inner-pnl-modified-ui.txt
50-inner-pnl-modified.jpg
50-inner-pnl-modified.png
50-inner-pnl-scroll-ui.txt
50-inner-pnl-scroll.jpg
50-inner-pnl-scroll.png
50-inner-pnl-start-ui.txt
50-inner-pnl-start.jpg
50-inner-pnl-start.png
50-inner-relaunch-ui.txt
50-inner-reset-ui.txt
50-inner-reset.jpg
50-inner-reset.png
50-inner-sort-clear-attempt1-ui.txt
50-inner-sort-clear-attempt1.jpg
50-inner-sort-clear-attempt1.png
50-inner-sort-clear-attempt2-ui.txt
50-inner-sort-clear-attempt3-ui.txt
50-inner-sort-clear-attempt4-ui.txt
50-inner-sort-clear-attempt5-ui.txt
50-inner-sort-first-ui.txt
50-inner-sort-first.jpg
50-inner-sort-first.png
50-inner-sort-second-ui.txt
50-inner-sort-second.jpg
50-inner-sort-second.png
60-cover-list.jpg
60-cover-list.png
60-cover-pnl.jpg
60-cover-pnl.png
60-inner-detail-ui.txt
60-inner-detail.jpg
60-inner-detail.png
60-inner-list-ui.txt
60-inner-list.jpg
60-inner-list.png
60-inner-lockcheck.txt
60-inner-news-foreground.txt
60-inner-news-lockcheck.txt
60-inner-news-ui.txt
60-inner-news.jpg
60-inner-news.png
60-inner-pnl.jpg
60-inner-pnl.png
90-after-inner-list-bottom-ui.txt
90-after-inner-list-bottom.jpg
90-after-inner-list-bottom.png
90-after-inner-list-top-ui.txt
90-after-inner-list-top.jpg
90-after-inner-list-top.png
90-after-inner-positions.jpg
90-after-inner-positions.png
90-cover-list-ui.txt
90-final-settings-ui.txt
90-inner-widget-interval.jpg
90-inner-widget-interval.png
90-menu-ui.txt
90-return-ui.txt
CODEX_REPORT.md
REPORT_NOTES.md
after_positions.txt
after_watchlist_order.txt
alarm_dump_after_relaunch.txt
alarm_dump_final.txt
alarm_dump_inner.txt
alarm_dump_running.txt
alarm_dump_start.txt
alarm_marketviewer_start.txt
apk_mac_sha.txt
appops_exact.txt
appops_exact_uid.txt
before_positions.txt
before_settings.txt
before_watchlist_order.txt
device_start.txt
device_state_start.txt
file_inventory.txt
final-base.apk
final_apk_sha.txt
final_installed_path.txt
final_settings.txt
gfxinfo_cover_list.txt
gfxinfo_cover_pnl.txt
gfxinfo_inner_detail.txt
gfxinfo_inner_list.txt
gfxinfo_inner_news.txt
gfxinfo_inner_pnl.txt
idle_019b.sh
idle_cover_list.txt
idle_cover_pnl.txt
idle_inner_detail.txt
idle_inner_list.txt
idle_inner_news.txt
idle_inner_pnl.txt
idle_summary.json
install.txt
install_data_comparison.txt
installed-base.apk
installed_apk_sha.txt
installed_path.txt
job_quote_worker_start.txt
jobscheduler.txt
jobscheduler_mid.txt
keyguard_trust.txt
keyguard_window.txt
logcat_alarm_run.txt
logcat_stopped.txt
package_exact.txt
package_full.txt
shot.sh
test_actions.txt
version_after.txt
version_before.txt
widget_size_logcat.txt
widgets_dump.txt
widgets_filtered.txt
```
