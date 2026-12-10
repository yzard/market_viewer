# Market Viewer 0.1.9 — Round 8j P&L Re-Sort After Refresh Evidence Manifest

Tests commit `10954d8` follows round 8j design spec `ed83c36` (`docs/design/round8j-pnl-resort.md`) on base `717ad8f` (round 8i). Version remains `0.1.9` (`versionCode = 10`). **No production code (`src/android/app/src/main/**`) was modified** — every step of the header sort cycle already sorts by the latest post-refresh values (**LATEST**).

All captures were produced on the API 35 Pixel 6 Docker emulator (`America/New_York`, 420 dpi, Dark theme, Chinese UI, airplane mode, fictional deterministic quote phases A–F via `FixtureApplication.testSource` — no real holdings or network data) at Fold cover (`345 × 840 dp`) and inner (`1100 × 840 dp`) widths via `MARKET_CAPTURE_SUITES=round8j-resort ./build_android.sh screenshots`. On the cover display, the table is scrolled horizontally so both `价格` and `持仓市值` (along with the frozen `代码` column and the active `▴`/`▾` sort indicator) are completely visible in every frame.

- **Total PNGs:** 18 (all `< 300,000` bytes; largest is `pnl-resort-r8j-03-price-asc-cover-zh.png` at `189,994` bytes).
- **Verdict:** **LATEST** confirmed at every cycle step (steps 0–10) at both `345 dp` (cover overlay) and `1100 dp` (inner pane) in both `zh` and `en`.

## Build, tests, lint, and idle frames

- **Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,123,962` bytes
  - SHA-256: `6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8` (identical to round 8i `717ad8f`, confirming zero production code changes)
- **Unit tests:** `173 / 173` passed (`0` failed, `0` skipped; includes `everySortTapChangesOrderKey` and `cycleAfterPriceChangeSortsByNewValues` in `PnlTableTest.kt`)
- **Connected Android tests:** `80 / 80` passed (`0` failed, `0` skipped; includes `PnlResortDeviceTest#headerSortCycleUsesLatestAfterRefreshZh` and `PnlResortDeviceTest#headerSortCycleUsesLatestAfterRefreshEn`)
- **Separate instrumentation checks:** `3 / 3` passed (Exact alarm access `1/1`, Idle redraw `1/1`, Chinese system locale `1/1`)
- **Android Lint:** `0` errors, `84` warnings

| Idle screen | Rendered frames | Sample (ms) |
| --- | ---: | ---: |
| `list` | 0 | 8000 |
| `detail` | 0 | 8000 |
| `detail-after-scrub` | 0 | 8000 |
| `detail-expanded` | 0 | 8000 |
| `pnl` | 0 | 8000 |
| `positions` | 0 | 8001 |

## Fixture Phases (A–F)

Holdings (`basisDate = 2026-12-09`, `Interval.Manual`): `NVDA` 100 sh, `VOO` 25 sh, `QQQ` 12 sh, `AAPL` 40 sh. All numbers match design §3.1 verbatim.

| Phase | NVDA | VOO | QQQ | AAPL | Market value (NVDA / VOO / QQQ / AAPL) |
| --- | ---: | ---: | ---: | ---: | --- |
| A (open) | $138.81 | $669.37 | $590.20 | $245.10 | $13,881 / $16,734.25 / $7,082.40 / $9,804 |
| B | $700.00 | $100.00 | $300.00 | $50.00 | $70,000 / $2,500 / $3,600 / $2,000 |
| C | $60.00 | $500.00 | $900.00 | $200.00 | $6,000 / $12,500 / $10,800 / $8,000 |
| D | $20.00 | $300.00 | $100.00 | $400.00 | $2,000 / $7,500 / $1,200 / $16,000 |
| E | $200.00 | $40.00 | $1,500.00 | $80.00 | $20,000 / $1,000 / $18,000 / $3,200 |
| F | $50.00 | $800.00 | $100.00 | $300.00 | $5,000 / $20,000 / $1,200 / $12,000 |

## Screenshots

| # | File | Bytes | Viewport | Step | Sort indicator | Visible order (top → bottom) | What it shows |
|---:|---|---:|---|---|---|---|---|
| 1 | [pnl-resort-r8j-01-open-cover-zh.png](pnl-resort-r8j-01-open-cover-zh.png) | 183,473 | Cover (`345 dp`) | Step 0 (phase A open) | `持仓市值▾` | `VOO, NVDA, AAPL, QQQ` | Baseline on open (`$47,501.65`); MV desc (`$16,734.25 → $7,082.40`) |
| 2 | [pnl-resort-r8j-01-open-inner-zh.png](pnl-resort-r8j-01-open-inner-zh.png) | 166,407 | Inner (`1100 dp`) | Step 0 (phase A open) | `持仓市值▾` | `VOO, NVDA, AAPL, QQQ` | Two-pane baseline on open (`$47,501.65`); MV desc |
| 3 | [pnl-resort-r8j-02-refreshed-frozen-cover-zh.png](pnl-resort-r8j-02-refreshed-frozen-cover-zh.png) | 189,656 | Cover (`345 dp`) | Step 1 (`advance("B")` + poll) | `持仓市值▾` | `VOO, NVDA, AAPL, QQQ` | Frozen across refresh/poll (`$78,100.00`); NVDA `$700.00 / $70,000.00` stays Row 2 below VOO `$2,500.00` |
| 4 | [pnl-resort-r8j-02-refreshed-frozen-inner-zh.png](pnl-resort-r8j-02-refreshed-frozen-inner-zh.png) | 172,240 | Inner (`1100 dp`) | Step 1 (`advance("B")` + poll) | `持仓市值▾` | `VOO, NVDA, AAPL, QQQ` | Two-pane frozen across refresh/poll (`12:00:10`); values updated to phase B, row order unchanged |
| 5 | [pnl-resort-r8j-03-price-asc-cover-zh.png](pnl-resort-r8j-03-price-asc-cover-zh.png) | 189,994 | Cover (`345 dp`) | Step 2 (tap `价格` 1st) | `价格▴` | `AAPL, VOO, QQQ, NVDA` | Sorted asc by latest phase B prices (`$50 → $100 → $300 → $700`), not phase A |
| 6 | [pnl-resort-r8j-03-price-asc-inner-zh.png](pnl-resort-r8j-03-price-asc-inner-zh.png) | 172,336 | Inner (`1100 dp`) | Step 2 (tap `价格` 1st) | `价格▴` | `AAPL, VOO, QQQ, NVDA` | Two-pane sorted asc by latest phase B prices |
| 7 | [pnl-resort-r8j-04-refreshed-frozen-asc-cover-zh.png](pnl-resort-r8j-04-refreshed-frozen-asc-cover-zh.png) | 186,971 | Cover (`345 dp`) | Step 3 (`advance("C")` + poll) | `价格▴` | `AAPL, VOO, QQQ, NVDA` | Frozen across phase C refresh/poll (`$37,300.00`); NVDA `$60.00` stays Row 4 |
| 8 | [pnl-resort-r8j-04-refreshed-frozen-asc-inner-zh.png](pnl-resort-r8j-04-refreshed-frozen-asc-inner-zh.png) | 169,300 | Inner (`1100 dp`) | Step 3 (`advance("C")` + poll) | `价格▴` | `AAPL, VOO, QQQ, NVDA` | Two-pane frozen across phase C refresh/poll (`12:00:20`) |
| 9 | [pnl-resort-r8j-05-price-desc-cover-zh.png](pnl-resort-r8j-05-price-desc-cover-zh.png) | 187,157 | Cover (`345 dp`) | Step 4 (tap `价格` 2nd) | `价格▾` | `QQQ, VOO, AAPL, NVDA` | Sorted desc by latest phase C prices (`$900 → $500 → $200 → $60`) |
| 10 | [pnl-resort-r8j-05-price-desc-inner-zh.png](pnl-resort-r8j-05-price-desc-inner-zh.png) | 169,079 | Inner (`1100 dp`) | Step 4 (tap `价格` 2nd) | `价格▾` | `QQQ, VOO, AAPL, NVDA` | Two-pane sorted desc by latest phase C prices |
| 11 | [pnl-resort-r8j-06-refreshed-frozen-desc-cover-zh.png](pnl-resort-r8j-06-refreshed-frozen-desc-cover-zh.png) | 187,306 | Cover (`345 dp`) | Step 5 (`advance("D")` + poll) | `价格▾` | `QQQ, VOO, AAPL, NVDA` | Frozen across phase D refresh/poll (`$26,700.00`); AAPL `$400.00` stays Row 3 |
| 12 | [pnl-resort-r8j-06-refreshed-frozen-desc-inner-zh.png](pnl-resort-r8j-06-refreshed-frozen-desc-inner-zh.png) | 169,810 | Inner (`1100 dp`) | Step 5 (`advance("D")` + poll) | `价格▾` | `QQQ, VOO, AAPL, NVDA` | Two-pane frozen across phase D refresh/poll (`12:00:30`) |
| 13 | [pnl-resort-r8j-07-default-mv-desc-cover-zh.png](pnl-resort-r8j-07-default-mv-desc-cover-zh.png) | 187,142 | Cover (`345 dp`) | Step 6 (tap `价格` 3rd → default) | `持仓市值▾` | `AAPL, VOO, NVDA, QQQ` | 3rd tap restores default MV desc using latest phase D values (`$16,000 → $7,500 → $2,000 → $1,200`) |
| 14 | [pnl-resort-r8j-07-default-mv-desc-inner-zh.png](pnl-resort-r8j-07-default-mv-desc-inner-zh.png) | 170,353 | Inner (`1100 dp`) | Step 6 (tap `价格` 3rd → default) | `持仓市值▾` | `AAPL, VOO, NVDA, QQQ` | Two-pane 3rd tap restores default MV desc using latest phase D values |
| 15 | [pnl-resort-r8j-08-mv-asc-cover-zh.png](pnl-resort-r8j-08-mv-asc-cover-zh.png) | 188,049 | Cover (`345 dp`) | Steps 7–8 (`advance("E")` + tap `持仓市值`) | `持仓市值▴` | `VOO, AAPL, QQQ, NVDA` | Frozen on E then toggled MV asc using latest phase E values (`$1,000 → $3,200 → $18,000 → $20,000`) |
| 16 | [pnl-resort-r8j-08-mv-asc-inner-zh.png](pnl-resort-r8j-08-mv-asc-inner-zh.png) | 170,053 | Inner (`1100 dp`) | Steps 7–8 (`advance("E")` + tap `持仓市值`) | `持仓市值▴` | `VOO, AAPL, QQQ, NVDA` | Two-pane MV asc using latest phase E values (`12:00:40`) |
| 17 | [pnl-resort-r8j-09-mv-desc-cover-zh.png](pnl-resort-r8j-09-mv-desc-cover-zh.png) | 187,485 | Cover (`345 dp`) | Steps 9–10 (`advance("F")` + tap `持仓市值`) | `持仓市值▾` | `VOO, AAPL, NVDA, QQQ` | Frozen on F then toggled MV desc using latest phase F values (`$20,000 → $12,000 → $5,000 → $1,200`) |
| 18 | [pnl-resort-r8j-09-mv-desc-inner-zh.png](pnl-resort-r8j-09-mv-desc-inner-zh.png) | 170,337 | Inner (`1100 dp`) | Steps 9–10 (`advance("F")` + tap `持仓市值`) | `持仓市值▾` | `VOO, AAPL, NVDA, QQQ` | Two-pane MV desc using latest phase F values (`12:00:50`) |
