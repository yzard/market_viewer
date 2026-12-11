# market_viewer 0.1.9 (vc10, multi-lot): Galaxy Z Fold 8, Round 9e

Thu Dec 10, 2026, ~06:44–07:03 AM ET.

## Tool / model
- Checked for `agy` again: still no CLI (`which agy`, `~/.local/bin/agy`, `/opt/homebrew/bin/agy` missing; Antigravity.app is present but has no `agy` binary).
- Device work was driven by **Codex CLI, model gpt-6-astra** (`/opt/homebrew/bin/codex exec -m gpt-6-astra -s danger-full-access`), brief `~/dev/market_viewer_verify_work/codex9e/BRIEF.md`.
- I ran no interactive device UI steps myself. I verified Codex's claims against screenshots, UI dumps and logs. Codex's own report: `CODEX_REPORT.md`.

## Install
- APK on Mac: `market-viewer-0.1.9d-vc10-debug.apk`, **13,119,373** bytes, SHA-256 **0c62126d0cf24e392a900848ad1b82879f9034841888bda73b79e87055fe5904** (apk_mac_sha.txt). Matches expected.
- Phone connected and unlocked (RFGL80ME0WA as `device`, keyguard not showing). No PIN entered.
- `adb install -r` Success. Pulled installed base.apk and final base.apk both match the same size/hash (installed_apk_sha.txt, final_apk_sha.txt).
- versionCode 10 / 0.1.9 before and after (hash distinguishes this build from the previous vc10).

## Results
| # | Item | Cover | Inner |
|---|---|---|---|
| 1 | Data migration | PASS (after cleanup) | **PASS** |
| 2 | 2×2 widget id 54 | **PASS** (5 rows; night/AH icons not in this session) | **PASS** (5 rows; same note) |
| 3 | P&L details + 开仓日期 sort | **PASS** | **PASS** |
| 4 | Multi-lot edit / merge / undo | **PASS** (merge, delete/undo, cleanup) | **PASS** (add, picker, merge, reorder persistence) |
| 5 | Chart crosshair / cover fling | **PARTIAL** | **PARTIAL** |
| 6 | Idle CPU/frames | not measured (optional) | **PASS** (all 4 pages) |

### 1) Migration
- Baseline before install: IBKR 16744 @ $11.58, NVDA 6400 @ $5.29; watchlist QQQ…ANT (00-before-inner-positions.jpg, before_*.txt).
- Immediately after install: same values and order; new 4-column edit table with 持仓日期 2026/12/08 on both lots (01-after-inner-positions.jpg).
- Final after cleanup: same two lots only (90-inner-final-positions.jpg, data_integrity.txt).

### 2) Widget
- Both cover and inner show **5** full rows (QQQ, IBKR, NVDA, SPCX, TSLA), no footer (10-cover-widget.jpg, 10-inner-widget.jpg).
- Pre-market session quotes/icons visible. Night and after-hours icons were not exercised in this pre-market session.
- Compared to round 9d references (reference-9d-*.jpg): symbol text taller (~27→31–33 px); no large gap before the session quote (widget_comparison.txt).
- `MVWidgetSize`: id=54 SmallWidget, `resolved=[257x217->5x40.0dp]` (widget_size_logcat.txt).

### 3) P&L details
- No date under the symbol; one line per row; rows tighter (~148→127 px between symbol rows on inner).
- 开仓日期 column is after 均价.
- Header taps: 升序 → 降序 → 未排序 with 持仓市值 降序 (3rd tap restores default). Confirmed on both screens (30-*-date-tap{1,2,3}.txt).

### 4) Multi-lot MSFT
- Magnifier on last row → pick MSFT → draft row + new empty row (40-inner-msft-new.jpg).
- Date picker opens; date required (defaults to today) (40-inner-date-picker.jpg).
- Lots: **10 @ $400 on 2026-12-01** and **20 @ $430 on 2026-12-05**.
- Merge math (msft_merge_math.txt): expected 30 shares, avg `(10×400+20×430)/30 = $420`, earliest **2026-12-01**. Observed on P&L (inner and cover): one MSFT row, 30, $420.00, 2026/12/01 (40-inner-msft-merged.jpg).
- Drag reorder of MSFT lots survived force-stop/relaunch; IBKR stayed before NVDA; originals not edited (40-inner-relaunch-order.jpg).
- Delete offered 撤销; undo restored the lot; then both MSFT lots deleted for real (40-cover-delete-undo.jpg, 40-cover-cleaned-positions.jpg).

### 5) Chart
- Held crosshair on NVDA 1日 and 1月: the white crosshair price tag does **not** cover right-axis tick numbers (50-*-crosshair-crop-3x.jpg).
- Limitation: the ordinary current-price tag (132.82) **disappears during the hold**, so simultaneous non-overlap with that tag is not proven → **PARTIAL**, not a full PASS.
- Cover fling to Dec 9 settled with no neighbouring-day edge sliver (50-cover-day-fling-settled.jpg).

### 6) Idle (inner, 61 s windows)
| View | Frames | FPS | CPU % of one core |
|---|---:|---:|---:|
| list | 10 | 0.16 | 1.1 |
| NVDA detail | 10 | 0.16 | 1.2 |
| P&L | 6 | 0.10 | 1.0 |
| positions | 1 | 0.02 | 0.1 |

## Data integrity & cleanup
- Watchlist before = after install = final: QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT.
- Positions final: IBKR 16744 @ $11.58 (2026/12/08), NVDA 6400 @ $5.29 (2026/12/08). No MSFT left.
- P&L 恢复默认; 持仓市值 descending (90-inner-final-pnl.jpg).
- Widget refresh still **15 分钟** (90-final-widget-settings.jpg).
- Settings at 07:01:51 ET: screen_off_timeout=30000, stay_on_while_plugged_in=2, accelerometer_rotation=0, mOverrideState=Optional.empty, committed OPENED (final_settings.txt).
- Final APK hash matches.

## Bugs / notes
1. During crosshair hold, the current-price axis tag disappears (so the “must not cover current-price tag” check cannot fully pass).
2. Night / after-hours widget icons not exercised in this pre-market session.
3. Blank-date validation on the edit table was not separately tested.
4. Cover idle samples were not taken.

## Best screenshots for 幕僚长
1. /workspace/market_viewer_verify_019d/00-before-inner-positions.jpg
2. /workspace/market_viewer_verify_019d/01-after-inner-positions.jpg
3. /workspace/market_viewer_verify_019d/10-inner-widget.jpg
4. /workspace/market_viewer_verify_019d/10-cover-widget.jpg
5. /workspace/market_viewer_verify_019d/40-inner-two-lots.jpg
6. /workspace/market_viewer_verify_019d/40-inner-msft-merged.jpg
7. /workspace/market_viewer_verify_019d/50-inner-day-crosshair-crop-3x.jpg
8. /workspace/market_viewer_verify_019d/90-inner-final-positions.jpg

Mac folder: `~/dev/market_viewer_verify_0.1.9d_shots/`. Box folder: `/workspace/market_viewer_verify_019d/` (JPGs + dumps + REPORT.md; PNGs/APKs left on the Mac).
