# Market Viewer 0.1.9 — Round 8i Stock Split Handling Evidence Manifest

Implementation `a333678` follows round 8i design spec `d09d672` (`docs/design/round8i-split-handling.md`) on base `52f9dfd` (round 8h). Version remains `0.1.9` (`versionCode = 10`, `LotBook.VERSION = 2`).

All captures were produced on the API 35 Pixel 6 Docker emulator (`America/New_York`, 420 dpi, Dark theme, airplane mode, fictional test split fixtures only — no real holdings or network data) at Fold cover (`345 × 840 dp`) and inner (`1100 × 840 dp`) widths, zh and en, via `MARKET_CAPTURE_SUITES=round8i ./build_android.sh screenshots`.

- **Total PNGs:** 14 (all `< 300,000` bytes; largest is `lots-r8i-split-history-cover-en.png` at `97,585` bytes).
- **Date picker path (I1, I3, I4):** Real Material 3 `DatePickerDialog` text-input mode (`06032024` / `02102026`); no store fallback needed.

## Build, tests, lint, and idle frames

- **Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,120,131` bytes
  - SHA-256: `bee2ebf32ea9ce46c080ebc6de34cc81310e722ec516df649cd539cf94378a4e`
- **Unit tests:** `168 / 168` passed (`0` failed, `0` skipped; includes T1–T15 in `LotsTest.kt`)
- **Connected Android tests:** `73 / 73` passed (`0` failed, `0` skipped; includes updated `PositionFlowTest` and I1–I4 in `LotTableDeviceTest.kt`)
- **Separate instrumentation checks:** `3 / 3` passed (Exact alarm access `1/1`, Idle redraw `1/1`, Chinese system locale `1/1`)
- **Android Lint:** `0` errors, `84` warnings

| Idle screen | Rendered frames | Sample (ms) |
| --- | ---: | ---: |
| `list` | 0 | 8000 |
| `detail` | 0 | 8000 |
| `detail-after-scrub` | 0 | 8000 |
| `detail-expanded` | 0 | 8000 |
| `pnl` | 0 | 8001 |
| `positions` | 0 | 8000 |

## Store-asserted totals

Total cost is not a column in 编辑持仓; it is asserted directly against `MarketStore` in `LotTableDeviceTest`:

- **I1 (typed lot, earlier split active):** NVDA `10 @ 1184.00`, `date = 2024-06-03`, `basisDate = 2026-12-09`, `totalCost = 11,840.00`, `history = []` after `checkSplits()` with active fake NVDA 10:1 split on `2024-06-10`.
- **I4 (later forward + reverse splits):**
  - Before (`2026-12-07`, `basisDate = 2026-12-07`): NVDA `20 @ 180.00` (`totalCost = 3,600.00`), AAPL `40 @ 210.40` (`totalCost = 8,416.00`), both `history = []`.
  - After (`2026-12-09`, following fake `2026-12-08` NVDA 2:1 forward and AAPL 1:4 reverse splits): NVDA `40 @ 90.00` (`totalCost = 3,600.00`, unchanged), AAPL `10 @ 841.60` (`totalCost = 8,416.00`, unchanged), both `basisDate = 2026-12-07` and `history.size = 1`; re-running `checkSplits()` is a no-op.

## Screenshots

| # | File | Bytes | Viewport | Locale | Source | What it shows |
|---:|---|---:|---|---|---|---|
| 1 | [lots-r8i-typed-cover-zh.png](lots-r8i-typed-cover-zh.png) | 65,255 | Cover (`345 dp`) | zh | I1 | 编辑持仓: NVDA `1184.00` / `10` / `24/06/03`, no split dot, after `checkSplits()` with 2024-06-10 10:1 split active |
| 2 | [lots-r8i-typed-cover-en.png](lots-r8i-typed-cover-en.png) | 72,988 | Cover (`345 dp`) | en | I1 | Positions: NVDA `1184.00` / `10` / `6/3/24`, no split dot, after `checkSplits()` |
| 3 | [lots-r8i-typed-inner-zh.png](lots-r8i-typed-inner-zh.png) | 76,365 | Inner (`1100 dp`) | zh | I1 | Two-pane 编辑持仓: NVDA `1184.00` / `10` / `2024/06/03`, no split dot, clock Dec 9 |
| 4 | [lots-r8i-typed-inner-en.png](lots-r8i-typed-inner-en.png) | 82,454 | Inner (`1100 dp`) | en | I1 | Two-pane Positions: NVDA `1184.00` / `10` / `Jun 3, 2024`, no split dot, clock Dec 9 |
| 5 | [lots-r8i-split-before-cover-zh.png](lots-r8i-split-before-cover-zh.png) | 75,681 | Cover (`345 dp`) | zh | I4 step 3 | Before `2026-12-08` splits (clock `2026-12-07`): NVDA `180.00` / `20`, AAPL `210.40` / `40`, `26/02/10`, no split dots |
| 6 | [lots-r8i-split-before-cover-en.png](lots-r8i-split-before-cover-en.png) | 84,353 | Cover (`345 dp`) | en | I4 step 3 | Before splits (`2026-12-07`): NVDA `180.00` / `20`, AAPL `210.40` / `40`, `2/10/26`, no split dots |
| 7 | [lots-r8i-split-before-inner-zh.png](lots-r8i-split-before-inner-zh.png) | 86,075 | Inner (`1100 dp`) | zh | I4 step 3 | Two-pane before splits (12月7日): NVDA `180.00` / `20`, AAPL `210.40` / `40`, `2026/02/10` |
| 8 | [lots-r8i-split-before-inner-en.png](lots-r8i-split-before-inner-en.png) | 91,303 | Inner (`1100 dp`) | en | I4 step 3 | Two-pane before splits (December 7): NVDA `180.00` / `20`, AAPL `210.40` / `40`, `Feb 10, 2026` |
| 9 | [lots-r8i-split-after-cover-zh.png](lots-r8i-split-after-cover-zh.png) | 75,509 | Cover (`345 dp`) | zh | I4 step 5 | After `2026-12-08` splits (clock `2026-12-09`): NVDA `90.00` / `40`, AAPL `841.60` / `10`, blue split markers on both dates |
| 10 | [lots-r8i-split-after-cover-en.png](lots-r8i-split-after-cover-en.png) | 84,454 | Cover (`345 dp`) | en | I4 step 5 | After splits (`2026-12-09`): NVDA `90.00` / `40`, AAPL `841.60` / `10`, blue split markers on both dates |
| 11 | [lots-r8i-split-after-inner-zh.png](lots-r8i-split-after-inner-zh.png) | 86,696 | Inner (`1100 dp`) | zh | I4 step 5 | Two-pane after splits (12月9日): NVDA `90.00` / `40`, AAPL `841.60` / `10`, blue split markers |
| 12 | [lots-r8i-split-after-inner-en.png](lots-r8i-split-after-inner-en.png) | 91,876 | Inner (`1100 dp`) | en | I4 step 5 | Two-pane after splits (December 9): NVDA `90.00` / `40`, AAPL `841.60` / `10`, blue split markers |
| 13 | [lots-r8i-split-history-cover-zh.png](lots-r8i-split-history-cover-zh.png) | 89,125 | Cover (`345 dp`) | zh | I4 after step 5 | Long-press NVDA date → `拆股记录 · NVDA` dialog: `拆股调整记录`, `2026年12月8日（2:1）：20 股 @ $180.00 → 40 股 @ $90.00` |
| 14 | [lots-r8i-split-history-cover-en.png](lots-r8i-split-history-cover-en.png) | 97,585 | Cover (`345 dp`) | en | I4 after step 5 | Long-press NVDA date → `Split history · NVDA` dialog: `Split adjustments`, `Dec 8, 2026 (2:1): 20 @ $180.00 → 40 @ $90.00` |
