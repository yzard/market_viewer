# Round 9c remainder — interrupted by device disconnection

All reported times are December 10, 2026, America/New_York (EST). Device logs use UTC+8 and are 13 hours ahead. Device access was lost before cleanup: final ADB device list was empty. This is a **disconnection**, not an observed keyguard/locked result. [Evidence](connection_failure.txt)

## A. Idle CPU and frames — completed

Foreground measurements used gfxinfo reset, /proc PID stat utime+stime deltas, CLK_TCK=100 and 61-second elapsed windows. CPU = ticks / 100 / seconds × 100; FPS = rendered frames / seconds. The helper polls gfxinfo every five seconds; these are idle-window rendering rates, not animation throughput. [Helper](idle_019b.sh)

| View | ET start–end | CPU ticks | One-core CPU | Frames | Mean FPS | Janky frames |
|---|---|---:|---:|---:|---:|---:|
| Two-pane main list + MSFT detail | 01:58:50–01:59:51 | 67 | 1.1% | 10 | 0.164 | 9 (90%) |
| NVDA detail chart, two-pane | 02:00:05–02:01:06 | 80 | 1.3% | 11 | 0.180 | 11 (100%) |
| P&L, two-pane | 02:01:18–02:02:19 | 87 | 1.4% | 9 | 0.148 | 7 (77.78%) |

Sources: [list](idle_list.txt), [detail](idle_detail.txt), [P&L](idle_pnl.txt); complete dumps: [list](gfxinfo_list.txt), [detail](gfxinfo_detail.txt), [P&L](gfxinfo_pnl.txt). Screens: [70](70-idle-list.jpg), [71 settled](71-idle-nvda-detail-settled.jpg), [72](72-idle-pnl.jpg). Initial NVDA screenshot caught loading; the pre-measurement UI dump already exposes the NVDA chart with 300 Nasdaq trades. [Initial screenshot](71-idle-nvda-detail.jpg), [UI](71-detail-ui.txt). A read-only UI dump occurred near the end of the list interval; no touch input was issued during any measured interval. [List UI](70-list-ui.txt)

## B. Exact alarm — partial observation, windowed delivery confirmed

SCHEDULE_EXACT_ALARM appops returned `No operations. Default mode: default`; this is not proof of a granted exact-alarm permission. [Appops](alarm_appops.txt)

The pending alarm was ELAPSED_WAKEUP/type 2, whenElapsed=3009303032, maxWhenElapsed=3009484388, window=181356 ms. Requested 02:00:15.618 ET; latest 02:03:16.974 ET. Actual broadcast at 02:03:16.977 ET was 181.359 seconds after the requested time, essentially the window end. Widget 54 updates followed at 02:03:26.155 and .165 ET. This observed alarm was **windowed, not exact**. [Start dump](alarm_home_start.txt), [filtered logs and history](exact_alarm_followup.txt)

The next scheduled alarm requested 02:08:26.124 ET with latest 02:12:11.102 ET (224978 ms window); its delivery was not captured. The observation process ran for six minutes, 02:02:31.063–02:08:31.093 ET, but live logging ended at 02:04:53.301 ET and the final dump failed because ADB disconnected. Therefore the required six-minute capture remains incomplete. Home foreground and screen awake/stay-on were confirmed at snapshots; later raw logs include another app activity, so uninterrupted home-screen state cannot be claimed. [Mid dump](alarm_home_mid.txt), [times](alarm_observation_times.txt), [raw log](alarm_logcat_raw.txt), [window](home_window.txt), [power](home_power.txt), [failure](connection_failure.txt)

## C–F. Remaining checks and cleanup — blocked

Normal force-stop/relaunch banner check, renewed news search/browser test, AAPL position removal, final app settings, full watchlist verification, screen-settings restoration/device-state reset, and installed base.apk pull/hash were **not completed** after disconnection. No final-state or installed-hash verification is claimed. [Failure](connection_failure.txt)

Last observed positions (before cleanup): IBKR 16744 shares at $11.58; NVDA 6400 shares at $5.29; throwaway AAPL 1 share at $350.00. **AAPL removal remains required.** [P&L UI](72-pnl-ui.txt)

Last observed list prefix: QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD, GOOG. The remaining list was not reverified after cleanup because cleanup did not occur; no final complete order is claimed. [List UI](70-list-ui.txt)

Last measured power state: Awake, stay-on=true. Required restoration remains pending: screen_off_timeout=30000; svc power stayon false; stay_on_while_plugged_in=2; accelerometer_rotation=0; device_state reset with mOverrideState=Optional.empty. These are requested targets, not verified final values. [Power snapshot](home_power.txt), [failure](connection_failure.txt)

## Findings / limitations

High jank percentages were recorded among very small idle frame samples (9–11 frames); CPU and rendering activity were low. No new functional bug is established from those metrics alone. Exact timing is not demonstrated: the observed alarm has a nonzero window. Banner/news and final cleanup checks remain untested in this remainder run. [Idle logs](idle_list.txt), [detail](idle_detail.txt), [P&L](idle_pnl.txt), [alarm followup](exact_alarm_followup.txt), [failure](connection_failure.txt)

## Files created in this run

- [70-idle-list.png](70-idle-list.png)
- [70-idle-list.jpg](70-idle-list.jpg)
- [70-list-ui.txt](70-list-ui.txt)
- [71-idle-nvda-detail.png](71-idle-nvda-detail.png)
- [71-idle-nvda-detail.jpg](71-idle-nvda-detail.jpg)
- [71-idle-nvda-detail-settled.png](71-idle-nvda-detail-settled.png)
- [71-idle-nvda-detail-settled.jpg](71-idle-nvda-detail-settled.jpg)
- [71-detail-ui.txt](71-detail-ui.txt)
- [72-idle-pnl.png](72-idle-pnl.png)
- [72-idle-pnl.jpg](72-idle-pnl.jpg)
- [72-pnl-ui.txt](72-pnl-ui.txt)
- [idle_019b.sh](idle_019b.sh)
- [idle_list.txt](idle_list.txt)
- [idle_detail.txt](idle_detail.txt)
- [idle_pnl.txt](idle_pnl.txt)
- [gfxinfo_list.txt](gfxinfo_list.txt)
- [gfxinfo_detail.txt](gfxinfo_detail.txt)
- [gfxinfo_pnl.txt](gfxinfo_pnl.txt)
- [alarm_appops.txt](alarm_appops.txt)
- [alarm_before.txt](alarm_before.txt)
- [alarm_home_start.txt](alarm_home_start.txt)
- [alarm_home_mid.txt](alarm_home_mid.txt)
- [alarm_home_end.txt](alarm_home_end.txt) — empty: final dump failed
- [alarm_logcat_raw.txt](alarm_logcat_raw.txt)
- [alarm_observation_times.txt](alarm_observation_times.txt)
- [home_window.txt](home_window.txt)
- [home_power.txt](home_power.txt)
- [exact_alarm_followup.txt](exact_alarm_followup.txt)
- [connection_failure.txt](connection_failure.txt)
- [CODEX_REPORT.md](market_viewer_0.1.9b_CODEX_REPORT.md)

Workspace helper also created: `/Users/zyin/dev/market_viewer_verify_work/idle_019b.sh` (copy linked above).

## Cleanup run

December 10, 2026, 02:17–02:19 EST (America/New_York). Completed C–G only; A and B were not repeated. Device was unlocked on the launcher; no PIN was entered. This run used the active cover display, with the phone physically CLOSED. Earlier C–F blocked statuses above are superseded by these results.

- **C — Banner:** Force-stopped and launched info.zhuoyin.marketviewer. No yellow offline/stale banner appeared in the initial or settled view. No airplane mode used. [Initial](80-relaunch.jpg), [settled](80-relaunch-settled.jpg), [launch UI](80-launch-ui.txt), [initial launcher](80-initial-keyguard-check.jpg).
- **D — News:** **news not present in UI**. Inspected NVDA detail through its bottom and the main menu; no 新闻/News panel or article list found. Browser launch/BACK and post-article FATAL check were therefore not applicable and are not claimed. [Detail](81-news-detail.jpg), [bottom](81-news-detail-bottom.jpg), [bottom UI](81-news-detail-bottom-ui.txt), [menu](81-menu.jpg), [menu UI](81-menu-ui.txt).
- **E — Positions:** Removed only AAPL 1 share @ $350 through 编辑持仓 → AAPL → 移除 → 清除. Final position count is 2: IBKR 16744 shares @ $11.58 and NVDA 6400 shares @ $5.29. AAPL is now under 自选股 · 无持仓. [Final positions](82-final-positions.jpg), [UI](82-final-positions-ui.txt). The earlier file named 82-positions-cleaned.jpg actually shows the confirmation dialog, and 83-settings.jpg shows the still-open AAPL edit sheet after that dialog was dismissed; neither is final-state evidence. The confirmation was subsequently reopened and accepted, as shown by the final positions evidence.
- **E — App settings:** Changed widget refresh from 5 to 15 分钟. Theme and language both 跟随系统; invert switch off (green positive/red negative preview). [Verified settings](83-verified-settings.jpg), [UI](83-verified-settings-ui.txt). Files named 83-final-settings capture the preceding 5-minute state, not the verified final state.
- **E — Watchlist:** Verified exact order from content-desc across overlapping scroll views: QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT. No watchlist ticker removed or reordered. [Order](final_watchlist_order.txt), [top UI](84-watchlist-top-ui.txt), [bottom UI](84-watchlist-bottom-ui.txt), [bottom image](84-watchlist-bottom.jpg).
- **F — Restore:** Executed screen_off_timeout=30000, svc power stayon false, then stay_on_while_plugged_in=2, accelerometer_rotation=0, and cmd device_state state reset. Readback confirms all three settings and mOverrideState=Optional.empty / Override Request active: false. [Final settings, 02:19:21 EST](final_settings.txt).
- **F — Installed APK:** pm path + pulled base.apk; 12,867,193 bytes. SHA-256 matches the supplied build exactly: 0cfbf05a83e6fb42b1612de86f9ef3d9b651eaed82f22d618aa8fc837ced1772. No reinstall. [Hash and path, 02:19:31 EST](final_apk_sha.txt), [pulled APK](85-final-base.apk).

Existing evidence files were preserved. No repository changes, pushes, or contacts were made.
