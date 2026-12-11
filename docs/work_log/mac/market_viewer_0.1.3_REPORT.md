# market_viewer v0.1.3 — on-device test, Galaxy Z Fold 8 (SM-F971U1, Android 17 / One UI), serial RFGL80ME0WA
Run: Sun Dec 6 2026, 10:46–11:15 PM ET (US 23/5 overnight live; trade date Mon Dec 7)

## APK
- Source: Arch (via `desk` ssh alias; 192.168.1.20 direct timed out) /home/zyin/dev/market_viewer/dist/android/debug/market-viewer-0.1.3-debug.apk, tip 07aaa90
- 12,033,795 bytes, sha256 d1d3916d22b4a29aaa5ff66430c4b52415bb8b6dacaf9836b02abbf13d631207 (match)
- Installed (user 0) versionName 0.1.3 / versionCode 4; pulled base.apk back from `pm path` → same sha256.

## Results
| Area | Result | Evidence |
|---|---|---|
| Overnight header (NVDA/AAPL/VOO/TSLA) | PASS | 02, 04, 05, 06 |
| Chart 1D overnight + caption | PASS (data lag is upstream) | 02, 04, 06 |
| Stats panel "Regular session · Fri Dec 4" | PASS | 03, 06 |
| Footer source line | PASS | 03, 06 |
| Watchlist (iOS Stocks style) | PASS (minor notes) | 01, 07, 18 |
| Detail ranges 1D/1W/1M/3M/1Y/5Y | PASS | 10-inner-TSLA-* |
| Search → same detail page | PASS | 08, 09 |
| Settings layout (one per row) | PASS | 12 |
| Theme Light / Dark / Follow System | PASS (app + widgets); system-toggle reaction not tested | 17–21 |
| Invert gain/loss colors | PASS (app capsules, overnight %, sparklines, widgets) | 22–24 |
| Refresh interval 1/5/15/30/60/manual | PARTIAL: options present & selectable; timed behaviour not verified (phone locked) | 12 |
| Widget 4x4 | PASS | 15, 16, 21, 24 |
| Widget 2x4 | PASS | 15, 16 |
| Widget 2x2 | PASS | 15, 16 |
| Widget refresh control | NOT VERIFIED (phone locked right before tap) | — |
| Widget row height (One UI) | PASS on inner screen (rows compact, not oversized) | 15 |
| Cover screen layout | PASS (list, NVDA/VOO/AAPL detail) | 01–05 |
| Inner screen layout | PASS | 06–24 |
| Fold/unfold | PARTIAL: unfold done via `cmd device_state state 3` override (phone physically closed); app relaid out correctly cover→inner with state kept. Fold-back/cover widgets not done (phone locked). | 05→06 |

### Overnight details
- NVDA: large 138.81, "-11.76 (-7.81%) At close · Fri Dec 4"; Overnight 137.09 -1.72 (-1.24%) · 10:48 PM EST; "Mon Dec 7 trading day"; "Schedule: US 23/5 · Nasdaq"; NasdaqGS · USD.
- VOO: "Schedule: US 23/5 · NYSE Arca", NYSEArca · USD, overnight 668.37 -0.15%; overnight shading ends at 4 AM.
- AAPL/TSLA: Nasdaq schedule, same structure.
- 1D axis 9 PM / 4 AM / 9:30 / 4 PM / 8 PM ET; first point Sun 9:00 PM; OVERNIGHT/PRE/REGULAR/POST bands + legend; now-marker; prev-close dashed line.
- Caption "Nasdaq last sale · through 10:01 PM" below plot, amber, no overlap. Header quote stays current (10:48 → 10:51 after pull-to-refresh) while chart lags.
- Stats: "KEY STATISTICS — Regular session · Fri Dec 4": NVDA O 140.05 H 141.18 L 136.51 C 138.81 PrevClose 150.57, 52W 243.37/124.50, Vol 345.8M.
- Footer: "Yahoo Finance · BOATS Real Time Price · Pull to refresh".
- Public cross-check: Yahoo chart meta regularMarketPrice NVDA 138.81 / AAPL 345.87 / VOO 669.37 / QQQ 654.41 (all match). Nasdaq api "Global Trading Session" NVDA $137.10 -1.23% @10:49 PM ET vs app 137.09 -1.24% @10:48 (match).
- Chart lag: api.nasdaq.com/.../AAPL/chart?charttype=real at 10:52 PM also ended at 10:01 PM, so lag is upstream; app correctly flags it stale/amber.

### Widgets (inner home screen, pinned via debug WidgetPreviewActivity → One UI pin dialog)
- One UI cell sizes: 4x4 = 467×490 dp, 2x4 = 467×219 dp, 2x2 = 223×219 dp.
- 4x4 header "Stocks Dec 7 · ☾ Overnight · 10:52 PM · ⟳"; footer "Close: Fri Dec 4 · ☾ Live overnight"; 6 rows visible.
- Rows: capsule = regular % (VOO -1.49%), separate "☾ Overnight 668.39 -0.15%" line (4x4, 2x4).
- 2x4 footer "☾ Overnight · Dec 7 · Fri close · 10:52 PM ↻".
- 2x2: moon tag per ticker, footer "☾ Overnight · Close · Dec 4".
- Vertical scroll works in all three (more tickers: AAPL, GOOG, AMZN, META, TSLA…).
- Theme Light and Invert ON both re-rendered all three widgets immediately.

## Issues (no blocking bugs found)
1. (minor UX) List header "☾ Overnight · Mon Dec 7 · 10:48 PM EST" puts the trade date next to the Sunday wall-clock time, reading as "Monday 10:48 PM". Suggest "Mon Dec 7 session · as of Sun 10:48 PM" or similar. Shot 01-cover-list-dark.
2. (minor) Big date under "Stocks" follows the system locale ("十二月 6") while the rest of the UI is English → mixed-language header on a zh-CN phone. Shot 01/07.
3. (cosmetic) Footer wording differs per widget size: 4x4 "Close: Fri Dec 4", 2x4 "Fri close", 2x2 "Close · Dec 4". Shot 15.
4. (cosmetic) On first open, 52W High/Low show "—" until stats load (~10 s), then fill in. Shot 02 (first) vs 03.
5. (observation) Widget timestamps stayed 10:52 PM until at least 11:03 PM with the default 15-min interval (WorkManager periodic job pending). Consistent with 15-min period; not proven a bug.

## One UI quirks
- `screencap` needs `-d <id>` on the Fold (2 displays): cover 4630947123231501204 (1248×1972), inner 4630947004648141459.
- Samsung keyboard was in Chinese pinyin; `adb input text` got stuck in composition until switched to English (globe key). Keyboard left on English layout.
- `cmd device_state state 3` works to force inner display while physically closed (reset afterwards).
- Pin dialog is One UI "是否添加至主屏幕？/添加"; pinned widgets went to the last home page pair (pages 5–6 of 6).
- `pm list packages` without `--user 0` fails (Secure Folder user 150).

## Permissions granted
None. The app requests no notification permission; battery optimization not changed (app not whitelisted).

## Interruption
At 12:02:53 device time (~11:02 PM ET) the phone went to sleep with reason `power_button` (not sent by me; `svc power stayon true` was active) and locked behind the PIN. Waited 8 min, still locked; did not enter the PIN. Untested afterwards: timed refresh 1/5 min/manual, widget ⟳ tap, Follow-System reacting to a system light/dark switch, physical fold/unfold, cover-screen widgets, settings screenshots on cover.

## State left on phone
- Screen settings restored: screen_off_timeout 30000, stay_on_while_plugged_in 2 (originals); device_state override reset (CLOSED); system night mode unchanged (yes).
- market_viewer 0.1.3 debug installed; **app Theme = Light and Invert Gain/Loss = ON** (need reverting to Follow System / off after unlock).
- Three market_viewer widgets (4x4, 2x4, 2x2) remain on the inner home screen, last page.
- eBay/Amazon folder untouched.
