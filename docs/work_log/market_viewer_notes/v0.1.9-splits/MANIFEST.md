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

---

## Round 8i Addendum — Refresh Navigation & P&L Stability Evidence

Implementation `023a2ce` follows round 8i addendum design spec `62c9091` (`docs/design/round8i-refresh-navigation.md`) on base `378c080`. Version remains `0.1.9` (`versionCode = 10`).

Captures were produced on the API 35 Pixel 6 Docker emulator (`America/New_York`, 420 dpi, Dark theme, airplane mode, fictional test holdings and price-swapping fake quotes only) via `MARKET_CAPTURE_SUITES=round8i-nav ./build_android.sh screenshots` (plus 2 pre-fix Step 0 repro captures on `378c080`/`62c9091`).

- **Addendum PNGs:** 20 (18 post-fix + 2 pre-fix before-repro; all `< 300,000` bytes; largest is `209,411` bytes).
- **Updated Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,123,962` bytes
  - SHA-256: `6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8`
- **Unit tests:** `171 / 171` passed (`0` failed, `0` skipped; includes U1–U3 in `PnlTableTest.kt`)
- **Connected Android tests:** `78 / 78` passed (`0` failed, `0` skipped; includes N1–N5 in `RefreshNavigationDeviceTest.kt`)
- **Separate instrumentation checks:** `3 / 3` passed (Exact alarm access `1/1`, Idle redraw `1/1`, Chinese system locale `1/1`)
- **Android Lint:** `0` errors, `84` warnings
- **Idle redraw frames (`8000–8001 ms` each):** `list = 0`, `detail = 0`, `detail-after-scrub = 0`, `detail-expanded = 0`, `pnl = 0`, `positions = 0`

### Step 0 Pre-Fix Repro Summary (on `378c080` / `62c9091`)

- **Repro A (tap-through — CONFIRMED):**
  - Cover P&L: tapping empty space below footnote (`bottom - 24 dp`) closed P&L and dropped back to `股市` (`nav-r8i-pnl-tap-empty-before-cover-zh.png`).
  - Cover Positions: tapping static title `持仓` with an unsaved AMD draft row closed Positions without showing the discard dialog and dropped the draft.
  - Inner P&L pane: tapping empty space below the footnote at the hidden `StockDetail` `PositionCard` `编辑` coordinate (`Offset(2754, 2026.5)`) opened `持仓 · NVDA` (`SymbolLotsSheet`) directly on top of P&L (`nav-r8i-pnl-tap-empty-before-inner-zh.png`).
- **Repro B (refreshes alone, no touch):** 3× `app.refresh()` + 2 live foreground poll cycles (11 quote ticks) on P&L, and 3× `app.refresh()` on Positions with `123.4` typed, NEVER navigated away.
- **Repro C (P&L row shuffle):** NVDA and VOO swapped row positions live during Repro B (`nvdaTop 1161 → 1034`, `vooTop 1034 → 1161`); fixed by F2 + F3.

### Addendum Screenshots

| # | File | Bytes | Viewport | Locale | Source | What it shows |
|---:|---|---:|---|---|---|---|
| 1 | [nav-r8i-pnl-tap-empty-before-cover-zh.png](nav-r8i-pnl-tap-empty-before-cover-zh.png) | 181,126 | Cover (`345 dp`) | zh | Step 0 before fix | Pre-fix tap-through on cover P&L bottom empty space drops back to `股市` watchlist |
| 2 | [nav-r8i-pnl-tap-empty-before-inner-zh.png](nav-r8i-pnl-tap-empty-before-inner-zh.png) | 140,210 | Inner (`1100 dp`) | zh | Step 0 before fix | Pre-fix tap-through on inner P&L empty space triggers hidden detail's `编辑`, opening `持仓 · NVDA` sheet over P&L |
| 3 | [nav-r8i-pnl-before-refresh-cover-zh.png](nav-r8i-pnl-before-refresh-cover-zh.png) | 192,557 | Cover (`345 dp`) | zh | N1 before | 盈亏 scrolled to footnote before refresh (`$57,080.65`, rows `VOO, NVDA, AAPL, QQQ, TSLA, AMD`) |
| 4 | [nav-r8i-pnl-before-refresh-cover-en.png](nav-r8i-pnl-before-refresh-cover-en.png) | 199,524 | Cover (`345 dp`) | en | N1 before | P&L scrolled to footnote before refresh (`$57,080.65`, rows `VOO, NVDA, ...`) |
| 5 | [nav-r8i-pnl-before-refresh-inner-zh.png](nav-r8i-pnl-before-refresh-inner-zh.png) | 207,091 | Inner (`1100 dp`) | zh | N1 before | Two-pane 盈亏 before refresh (`VOO $16,734.25` above `NVDA $13,881.00`) |
| 6 | [nav-r8i-pnl-before-refresh-inner-en.png](nav-r8i-pnl-before-refresh-inner-en.png) | 209,411 | Inner (`1100 dp`) | en | N1 before | Two-pane P&L before refresh (`VOO $16,734.25` above `NVDA $13,881.00`) |
| 7 | [nav-r8i-pnl-after-refresh-cover-zh.png](nav-r8i-pnl-after-refresh-cover-zh.png) | 190,848 | Cover (`345 dp`) | zh | N1 after | 盈亏 after 3× `app.refresh()` + ≥2 live polls: total updated to `$61,470.70`, same page/scroll/frozen row order (`VOO` still above `NVDA`) |
| 8 | [nav-r8i-pnl-after-refresh-cover-en.png](nav-r8i-pnl-after-refresh-cover-en.png) | 198,540 | Cover (`345 dp`) | en | N1 after | P&L after 3× refresh + ≥2 polls: `$61,470.70`, same scroll and frozen row order |
| 9 | [nav-r8i-pnl-after-refresh-inner-zh.png](nav-r8i-pnl-after-refresh-inner-zh.png) | 206,879 | Inner (`1100 dp`) | zh | N1 after | Two-pane 盈亏 after refresh/polls: `NVDA $19,615.00` > `VOO $15,278.75`, yet `VOO` stays Row 1 above `NVDA` Row 2 |
| 10 | [nav-r8i-pnl-after-refresh-inner-en.png](nav-r8i-pnl-after-refresh-inner-en.png) | 209,029 | Inner (`1100 dp`) | en | N1 after | Two-pane P&L after refresh/polls: live values updated (`$61,470.70`), frozen order & pixel positions kept |
| 11 | [nav-r8i-pnl-after-tap-empty-cover-zh.png](nav-r8i-pnl-after-tap-empty-cover-zh.png) | 192,589 | Cover (`345 dp`) | zh | N2 | 盈亏 still open after tapping title, eyebrow, and bottom empty space |
| 12 | [nav-r8i-pnl-after-tap-empty-cover-en.png](nav-r8i-pnl-after-tap-empty-cover-en.png) | 199,947 | Cover (`345 dp`) | en | N2 | P&L still open after tapping title, eyebrow, and bottom empty space |
| 13 | [nav-r8i-pnl-after-tap-empty-inner-zh.png](nav-r8i-pnl-after-tap-empty-inner-zh.png) | 207,178 | Inner (`1100 dp`) | zh | N2 | Two-pane 盈亏 still open after static taps + tapping over hidden detail's `编辑`; no sheet popped up, detail range & watchlist unchanged |
| 14 | [nav-r8i-pnl-after-tap-empty-inner-en.png](nav-r8i-pnl-after-tap-empty-inner-en.png) | 209,411 | Inner (`1100 dp`) | en | N2 | Two-pane P&L still open after static/empty taps; hidden detail untouched |
| 15 | [nav-r8i-edit-after-refresh-cover-zh.png](nav-r8i-edit-after-refresh-cover-zh.png) | 165,992 | Cover (`345 dp`) | zh | N3 | 编辑持仓 after 3× refresh + title tap: `123.4` in NVDA cost field with active focus underline, `AMD` draft row intact |
| 16 | [nav-r8i-edit-after-refresh-cover-en.png](nav-r8i-edit-after-refresh-cover-en.png) | 173,441 | Cover (`345 dp`) | en | N3 | Positions after 3× refresh + title tap: `123.4` focused in NVDA cost, `AMD` draft row intact |
| 17 | [nav-r8i-edit-after-refresh-inner-zh.png](nav-r8i-edit-after-refresh-inner-zh.png) | 140,981 | Inner (`1100 dp`) | zh | N3 | Two-pane 编辑持仓: sidebar quotes updated live while `123.4` input, focus, and `AMD` draft row stay intact |
| 18 | [nav-r8i-edit-after-refresh-inner-en.png](nav-r8i-edit-after-refresh-inner-en.png) | 149,199 | Inner (`1100 dp`) | en | N3 | Two-pane Positions: sidebar quotes updated live while `123.4` input, focus, and `AMD` draft row stay intact |
| 19 | [nav-r8i-detail-sheet-after-refresh-cover-zh.png](nav-r8i-detail-sheet-after-refresh-cover-zh.png) | 116,195 | Cover (`345 dp`) | zh | N4 | Cover NVDA detail `持仓 · NVDA` modal bottom sheet remains open across 3× refresh + ≥2 live polls |
| 20 | [nav-r8i-detail-sheet-after-refresh-cover-en.png](nav-r8i-detail-sheet-after-refresh-cover-en.png) | 115,139 | Cover (`345 dp`) | en | N4 | Cover NVDA detail `Positions · NVDA` modal bottom sheet remains open across 3× refresh + ≥2 live polls |
