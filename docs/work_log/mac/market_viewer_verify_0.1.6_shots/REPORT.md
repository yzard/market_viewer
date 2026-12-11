# market_viewer v0.1.6: device verification (Galaxy Z Fold 8, SM-F971U1, One UI)
Date: Mon Dec 7, 2026, 03:10–04:02 AM ET. This round was cut short by the v0.1.7 steering at 03:57 AM ET; the remaining items were carried over to 0.1.7.

## Install
- APK sha256 9bbca07ed6137a3e23fd35d73a7ddd7605f5402738a3c9ed01f9db469672348c (12,692,881 bytes), installed with `adb install -r --user 0` over 0.1.5.
- versionCode 7, versionName 0.1.6.
- The pulled-back base.apk sha256 is identical (MATCH).

## Results
| # | Item | Result | Notes |
|---|---|---|---|
| 3 | In-app realtime (overnight) | PASS (with 1 perf issue) | Updates at about 30–31 s: 03:11:22, :53, 03:12:23, :54, 03:17:27. A 20 fps screen recording showed each update landing in one frame, changing only the price/header/chart. No intermediate blank frames, no flicker, no scroll jumps, no full reload. See rt-update-before-after.jpg. |
| 3 | Polling stops in background | PASS | After HOME, the app's CPU ticks stayed flat (9866) for 60 s and there were no app TCP sockets. Logcat: "stop animation in background states". |
| 3 | **ISSUE: continuous rendering at idle** | FAIL (perf) | In the foreground with no visible change, `dumpsys gfxinfo` counted 996 frames in about 20 s (about 50 fps), and `top` showed about 35–40 % CPU (703 ticks / 20 s). Rapid screencaps were pixel-identical, so an invisible infinite animation or recomposition is running. Side effect: `uiautomator dump` fails with "could not get idle state" anywhere in the app. 0.1.5 dumped fine. Likely a battery drain. |
| 3 | Live footer in Edit Watchlist | minor | In Edit Watchlist mode, live polling pauses and after about 40 s the detail footer shows "行情延迟 · 重试中" (delayed · retrying) until you tap 完成. The label is misleading (shots 35/37/39/44). |
| 1 | Language Follow System / English / 简体中文 | PASS | The switch is immediate for the list, detail, settings, search, edit watchlist, MY POSITION, the delete/restore dialogs and all 5 widgets. No mixed languages and no clipped Chinese seen. |
| 1 | **Timezone text** | FLAG | English shows "Mon 3:22 AM EST". Chinese detail header shows "周一 03:28 **GMT-05:00**", not 美东 or EST (the chart axis already says 美东). The Chinese list header and widgets show no zone at all. |
| 1 | EN wording nit | minor | The English list header and 2x4 widget footer say "Mon Dec 7 day"; the widget 4x4 says "Mon Dec 7 trading day". "trading" looks truncated or dropped. |
| 2 | Widget refresh interval dropdown | PASS | One row, "小组件刷新频率 / Widget refresh interval", with the caption "app updates live while open; this only controls widget background refresh". Options: 1 min / 5 min (market hours, overnight 5 min), 15 min (default), 30 min, 1 h, Manual. After choosing 1 min overnight, an idle widget alarm was due 5 min after the last refresh (03:39:46) and fired at 03:43:31. That is an inexact window of about 3 m 45 s. The widgets updated 03:34 → 03:43. |
| 4 | Position add/edit/clear | PASS | 10 sh @120 → MV $1,367.30 at 136.73 (overnight). Unrealized P&L +$167.30 (+13.94 %). Day P&L equals the vs-cost value when opened today. Edited to 20 sh → $2,734.00 / +$334.00. Clearing asks for confirmation ("清除 NVDA 持仓?") and then shows "添加持仓". The watchlist row tag reads "10 sh"/"20股", then disappears. Widgets never show the position. |
| 4 | Add-position dialog, landscape + keyboard | minor | With the keyboard up, Save is hidden behind it and the dialog doesn't scroll; you have to dismiss the keyboard first. |
| 5 | Undo refetch on widgets | PASS | Removed META, then Undo: widgets show META 625.70 / 夜盘 625.00 with no "—" or N/A. |
| 5 | Landscape footer | PASS | "Live · Updated … · Yahoo Finance · BOATS Real Time Price" is fully visible above the gesture bar (shot 13/19). |
| 5 | 2x2/2x4 whole rows, no overnight line | PASS (0.1.6) | 5 whole rows, and the session only appears in the footer. Superseded by the 0.1.7 redesign. |
| 5 | 2x2 rounded corners | PASS | Ticker and price are clear of One UI's corners in both languages (widgets-2x2-2x4-corners-en-zh.jpg). A thin scrollbar is visible at the right edge. |
| 5 | Undo snackbar duration | PASS | Visible from about 0.9 s to about 6.7 s, gone by about 7.7 s, so about 7 s. It overlaps the Restore Default button while shown. |
| 5 | Collapsed header, two-pane portrait | PASS | The "股市" header has a solid background (shot 48). |
| 6 | Two-pane landscape/portrait, cover single-pane | PASS | Shots 11, 47/48, 49/50. |
| 6 | Reorder → widgets follow → Restore Default | PASS | TSLA moved to #2 and the widgets followed. Restore Default (confirm dialog) brought back the 11 tickers in default order, with AAPL refetched. |

Other notes:
- The menu "立即刷新 · 10分钟前" shows widget/full refresh age even while live polling is current.
- Intraday chart "截至 HH:MM" lags the header by about 1–4 min.
- The Chinese system locale is zh-Hans-CN, so Follow System resolves to Chinese.

## Overnight → pre-market handoff (0.1.6, NVDA detail open, frames every 8 s from 03:58:31 to 04:02:08 ET)
- At 03:58:31 the app still showed the overnight price 137.02 with a quote time of 03:54.
- **ISSUE: flip-flop between 03:58 and 04:00.**
  - On alternate polls (03:58:39, 03:59:21) it showed "夜盘 暂无夜盘成交" (no overnight trade), and every list row dropped its overnight sub-line.
  - The next poll (03:59:13) brought back 137.02 and the sub-lines.
  - So the rows grow and shrink and the list jumps every 15–30 s during the last minutes after Nasdaq's 3:55 cutoff.
- At 04:00:03 it changed to "☆ 盘前 等待报价" (waiting), with no row sub-lines.
- From 04:00:36 it showed "盘前 136.67", the pre-market sub-lines came back, and the header read 04:00 GMT-05:00.
- Contact sheet: work/ho_top.jpg. Composite: handoff-overnight-to-pre.jpg.

Final state: 0.1.6 was replaced by 0.1.7 at 04:02 ET. See /workspace/market_viewer_verify_017/REPORT.md.
