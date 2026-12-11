# Market Viewer 0.1.9 — Round 8g Evidence Manifest

Implementation `8f8b8c5` follows round 8g design specs `59ce2f5` on base `f497711`. The debug APK keeps version `0.1.9` (`versionCode = 10`).

All captures were produced on the API 35 Pixel 6 Docker emulator (`America/New_York`, 420 dpi, 28 dp widget corner radius) simulating Fold cover (`345 × 840 dp`) and inner (`1100 × 840 dp`) displays plus real Fold 2×2 bounds (`257 × 217 dp` inner, `272 × 234 dp` cover). Physical Z Fold 8 hardware was unavailable.

- **Total PNGs:** 140 (all `< 300,000` bytes; largest is `pnl-r8g-sort-reset-cover-zh.png` at 215,496 bytes).
- **Before baselines (30 widget + 12 chart PNGs):** Built and captured from untouched production source at `f497711` via a temporary detached git worktree.
- **After captures (98 PNGs):** Built and captured from `8f8b8c5`.

## Build, tests, and idle frames

- **Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,111,158` bytes
  - SHA-256: `1fcccd9fd3e2da25307b3adf11b366dc02a245129ebf93668031bf152e2bd998`
- **Unit tests:** `148 / 148` passed (`0` failed, `0` skipped)
- **Connected Android tests:** `68 / 68` passed (`0` failed, `0` skipped)
- **Separate instrumentation checks:** `3 / 3` passed (Exact alarm access `1/1`, Idle redraw `1/1`, Chinese system locale `1/1`)
- **Android Lint:** `0` errors, `84` warnings

| Idle screen | Rendered frames | Sample (ms) |
| --- | ---: | ---: |
| `list` | 0 | 8000 |
| `detail` | 0 | 8000 |
| `detail-expanded` | 0 | 8001 |
| `pnl` | 0 | 8000 |
| `positions` | 0 | 8000 |

## 2×2 widget measurements (before `f497711` vs after `8f8b8c5`)

Row count stays capped at 5 on tall cells and 4 on small/short cells (`132 × 140`, `196 × 156`). Note that `Min visible gap` measures `session_icon.left - symbol_text.right` across the 5 visible rows (`VOO`, `QQQ`, `IBKR`, `NVDA`, `SPCX`), whereas `WidgetFit` reserves symbol width for the widest ticker across the entire watchlist (`AMZN`/`META`/`GOOG`).

| 2×2 window (dp) | Session | Rows (before → after) | Fonts before (sym/sess/price/chg sp) | Fonts after (sym/sess/price/chg sp) | Sparkline after (dp) | Min visible gap (before → after dp) |
| --- | --- | ---: | --- | --- | ---: | ---: |
| reference (168 × 162) | overnight | 5 → 5 | 11.0 / 8.5 / 10.5 / 8.0 | 11.0 / 8.5 / 10.5 / 8.0 | 31 × 17 | 7.6 → 5.0 |
| cover (132 × 140) | overnight | 4 → 4 | 8.5 / 7.5 / 8.5 / 7.0 | 8.5 / 7.5 / 8.5 / 7.0 | 19 × 13 | 3.8 → 3.8 |
| cover-4x5 (152 × 180) | overnight | 5 → 5 | 10.0 / 8.0 / 10.0 / 8.0 | 10.0 / 8.0 / 10.0 / 8.0 | 26 × 14 | 5.0 → 5.0 |
| inner-portrait (168 × 200) | overnight | 5 → 5 | 11.0 / 8.5 / 10.5 / 8.0 | 11.0 / 8.5 / 10.5 / 8.0 | 31 × 17 | 6.9 → 5.0 |
| inner-landscape (196 × 156) | overnight | 4 → 4 | 12.5 / 9.5 / 11.5 / 9.0 | 13.5 / 10.5 / 12.5 / 9.5 | 29 × 16 | 17.1 → 7.2 |
| 132x200 (132 × 200) | overnight | 5 → 5 | 8.5 / 7.5 / 8.5 / 7.0 | 8.5 / 7.5 / 8.5 / 7.0 | 19 × 13 | 3.8 → 3.8 |
| 132x240 (132 × 240) | overnight | 5 → 5 | 8.5 / 7.5 / 8.5 / 7.0 | 8.5 / 7.5 / 8.5 / 7.0 | 19 × 13 | 3.8 → 3.8 |
| 152x240 (152 × 240) | overnight | 5 → 5 | 10.0 / 8.0 / 10.0 / 8.0 | 10.0 / 8.0 / 10.0 / 8.0 | 26 × 14 | 5.0 → 5.0 |
| 168x260 (168 × 260) | overnight | 5 → 5 | 11.0 / 8.5 / 10.5 / 8.0 | 11.0 / 8.5 / 10.5 / 8.0 | 31 × 17 | 5.0 → 5.0 |
| 196x300 (196 × 300) | overnight | 5 → 5 | 13.5 / 10.5 / 12.5 / 9.5 | 13.5 / 10.5 / 12.5 / 9.5 | 29 × 16 | 7.2 → 7.2 |
| 220x360 (220 × 360) | overnight | 5 → 5 | 14.5 / 11.0 / 13.5 / 10.5 | 16.0 / 12.0 / 14.5 / 11.5 | 29 × 16 | 10.7 → 8.4 |
| fold-inner-257x217 (257 × 217) | overnight | 5 → 5 | 12.5 / 9.5 / 11.5 / 9.0 | 15.5 / 12.0 / 14.5 / 11.0 | 30 × 16 | 44.6 → 8.4 |
| fold-cover-272x234 (272 × 234) | overnight | 5 → 5 | 13.0 / 10.0 / 12.0 / 9.5 | 17.0 / 12.5 / 15.5 / 12.0 | 34 × 18 | 48.0 → 8.8 |
| fold-inner-257x217 (257 × 217) | regular | 5 → 5 | 12.5 / 9.5 / 11.5 / 9.0 | 15.5 / 12.0 / 14.5 / 11.0 | 40 × 21 | - |
| fold-cover-272x234 (272 × 234) | regular | 5 → 5 | 13.0 / 10.0 / 12.0 / 9.5 | 17.0 / 12.5 / 15.5 / 12.0 | 40 × 21 | - |
| fold-inner-stress4digit (257 × 217) | overnight (4-digit) | — → 5 | — | 15.5 / 11.5 / 14.0 / 11.0 | 29 × 16 | — → 8.8 |
| fold-cover-stress4digit (272 × 234) | overnight (4-digit) | — → 5 | — | 16.5 / 12.5 / 15.0 / 12.0 | 30 × 16 | — → 8.4 |

## P&L holdings table (`open_date`, compact rows, sort cycle) — 18 PNGs

| Capture | PNG | Pixels | Bytes |
| --- | --- | ---: | ---: |
| pnl r8g default cover en | [pnl-r8g-default-cover-en.png](pnl-r8g-default-cover-en.png) | 720 × 1752 | 201,415 |
| pnl r8g default cover zh | [pnl-r8g-default-cover-zh.png](pnl-r8g-default-cover-zh.png) | 720 × 1752 | 195,221 |
| pnl r8g default inner en | [pnl-r8g-default-inner-en.png](pnl-r8g-default-inner-en.png) | 1280 × 977 | 209,862 |
| pnl r8g default inner zh | [pnl-r8g-default-inner-zh.png](pnl-r8g-default-inner-zh.png) | 1280 × 977 | 208,636 |
| pnl r8g edit sheet cover en | [pnl-r8g-edit-sheet-cover-en.png](pnl-r8g-edit-sheet-cover-en.png) | 720 × 1752 | 101,184 |
| pnl r8g edit sheet cover zh | [pnl-r8g-edit-sheet-cover-zh.png](pnl-r8g-edit-sheet-cover-zh.png) | 720 × 1752 | 97,351 |
| pnl r8g edit sheet inner en | [pnl-r8g-edit-sheet-inner-en.png](pnl-r8g-edit-sheet-inner-en.png) | 1280 × 977 | 140,423 |
| pnl r8g edit sheet inner zh | [pnl-r8g-edit-sheet-inner-zh.png](pnl-r8g-edit-sheet-inner-zh.png) | 1280 × 977 | 138,938 |
| pnl r8g scrolled frozen cover en | [pnl-r8g-scrolled-frozen-cover-en.png](pnl-r8g-scrolled-frozen-cover-en.png) | 720 × 1752 | 210,163 |
| pnl r8g scrolled frozen cover zh | [pnl-r8g-scrolled-frozen-cover-zh.png](pnl-r8g-scrolled-frozen-cover-zh.png) | 720 × 1752 | 201,514 |
| pnl r8g scrolled frozen inner en | [pnl-r8g-scrolled-frozen-inner-en.png](pnl-r8g-scrolled-frozen-inner-en.png) | 1280 × 977 | 210,168 |
| pnl r8g scrolled frozen inner zh | [pnl-r8g-scrolled-frozen-inner-zh.png](pnl-r8g-scrolled-frozen-inner-zh.png) | 1280 × 977 | 207,595 |
| pnl r8g sort reset cover zh | [pnl-r8g-sort-reset-cover-zh.png](pnl-r8g-sort-reset-cover-zh.png) | 720 × 1752 | 215,496 |
| pnl r8g sort reset inner en | [pnl-r8g-sort-reset-inner-en.png](pnl-r8g-sort-reset-inner-en.png) | 1280 × 977 | 209,862 |
| pnl r8g sorted open date cover en | [pnl-r8g-sorted-open-date-cover-en.png](pnl-r8g-sorted-open-date-cover-en.png) | 720 × 1752 | 201,752 |
| pnl r8g sorted open date cover zh | [pnl-r8g-sorted-open-date-cover-zh.png](pnl-r8g-sorted-open-date-cover-zh.png) | 720 × 1752 | 195,564 |
| pnl r8g sorted open date inner en | [pnl-r8g-sorted-open-date-inner-en.png](pnl-r8g-sorted-open-date-inner-en.png) | 1280 × 977 | 210,327 |
| pnl r8g sorted open date inner zh | [pnl-r8g-sorted-open-date-inner-zh.png](pnl-r8g-sorted-open-date-inner-zh.png) | 1280 × 977 | 208,324 |

## Positions lot editing (`positions.v2`, entry row, reorder, delete + Undo) — 35 PNGs

| Capture | PNG | Pixels | Bytes |
| --- | --- | ---: | ---: |
| lots r8g date picker cover en | [lots-r8g-date-picker-cover-en.png](lots-r8g-date-picker-cover-en.png) | 720 × 1752 | 94,752 |
| lots r8g date picker cover zh | [lots-r8g-date-picker-cover-zh.png](lots-r8g-date-picker-cover-zh.png) | 720 × 1752 | 90,279 |
| lots r8g date picker inner en | [lots-r8g-date-picker-inner-en.png](lots-r8g-date-picker-inner-en.png) | 1280 × 977 | 107,930 |
| lots r8g date picker inner zh | [lots-r8g-date-picker-inner-zh.png](lots-r8g-date-picker-inner-zh.png) | 1280 × 977 | 102,991 |
| lots r8g delete undo cover en | [lots-r8g-delete-undo-cover-en.png](lots-r8g-delete-undo-cover-en.png) | 720 × 1752 | 116,137 |
| lots r8g delete undo cover zh | [lots-r8g-delete-undo-cover-zh.png](lots-r8g-delete-undo-cover-zh.png) | 720 × 1752 | 113,522 |
| lots r8g edit multilot cover en | [lots-r8g-edit-multilot-cover-en.png](lots-r8g-edit-multilot-cover-en.png) | 720 × 1752 | 115,120 |
| lots r8g edit multilot cover zh | [lots-r8g-edit-multilot-cover-zh.png](lots-r8g-edit-multilot-cover-zh.png) | 720 × 1752 | 109,283 |
| lots r8g edit multilot inner en | [lots-r8g-edit-multilot-inner-en.png](lots-r8g-edit-multilot-inner-en.png) | 1280 × 977 | 109,945 |
| lots r8g edit multilot inner zh | [lots-r8g-edit-multilot-inner-zh.png](lots-r8g-edit-multilot-inner-zh.png) | 1280 × 977 | 106,474 |
| lots r8g edit table cover en | [lots-r8g-edit-table-cover-en.png](lots-r8g-edit-table-cover-en.png) | 720 × 1752 | 115,120 |
| lots r8g edit table cover zh | [lots-r8g-edit-table-cover-zh.png](lots-r8g-edit-table-cover-zh.png) | 720 × 1752 | 109,283 |
| lots r8g edit table inner en | [lots-r8g-edit-table-inner-en.png](lots-r8g-edit-table-inner-en.png) | 1280 × 977 | 109,945 |
| lots r8g edit table inner zh | [lots-r8g-edit-table-inner-zh.png](lots-r8g-edit-table-inner-zh.png) | 1280 × 977 | 106,474 |
| lots r8g entry after pick cover en | [lots-r8g-entry-after-pick-cover-en.png](lots-r8g-entry-after-pick-cover-en.png) | 720 × 1752 | 164,438 |
| lots r8g entry after pick cover zh | [lots-r8g-entry-after-pick-cover-zh.png](lots-r8g-entry-after-pick-cover-zh.png) | 720 × 1752 | 158,139 |
| lots r8g entry after pick inner en | [lots-r8g-entry-after-pick-inner-en.png](lots-r8g-entry-after-pick-inner-en.png) | 1280 × 977 | 132,484 |
| lots r8g entry after pick inner zh | [lots-r8g-entry-after-pick-inner-zh.png](lots-r8g-entry-after-pick-inner-zh.png) | 1280 × 977 | 126,739 |
| lots r8g magnifier search cover en | [lots-r8g-magnifier-search-cover-en.png](lots-r8g-magnifier-search-cover-en.png) | 720 × 1752 | 167,373 |
| lots r8g magnifier search cover zh | [lots-r8g-magnifier-search-cover-zh.png](lots-r8g-magnifier-search-cover-zh.png) | 720 × 1752 | 164,685 |
| lots r8g magnifier search inner en | [lots-r8g-magnifier-search-inner-en.png](lots-r8g-magnifier-search-inner-en.png) | 1280 × 977 | 134,726 |
| lots r8g magnifier search inner zh | [lots-r8g-magnifier-search-inner-zh.png](lots-r8g-magnifier-search-inner-zh.png) | 1280 × 977 | 131,179 |
| lots r8g pnl merged cover en | [lots-r8g-pnl-merged-cover-en.png](lots-r8g-pnl-merged-cover-en.png) | 720 × 1752 | 169,180 |
| lots r8g pnl merged cover zh | [lots-r8g-pnl-merged-cover-zh.png](lots-r8g-pnl-merged-cover-zh.png) | 720 × 1752 | 165,075 |
| lots r8g pnl merged inner en | [lots-r8g-pnl-merged-inner-en.png](lots-r8g-pnl-merged-inner-en.png) | 1280 × 977 | 156,583 |
| lots r8g pnl merged inner zh | [lots-r8g-pnl-merged-inner-zh.png](lots-r8g-pnl-merged-inner-zh.png) | 1280 × 977 | 153,529 |
| lots r8g reorder lifted cover zh | [lots-r8g-reorder-lifted-cover-zh.png](lots-r8g-reorder-lifted-cover-zh.png) | 720 × 1752 | 101,262 |
| lots r8g reordered cover en | [lots-r8g-reordered-cover-en.png](lots-r8g-reordered-cover-en.png) | 720 × 1752 | 112,812 |
| lots r8g reordered cover zh | [lots-r8g-reordered-cover-zh.png](lots-r8g-reordered-cover-zh.png) | 720 × 1752 | 106,815 |
| lots r8g reordered inner en | [lots-r8g-reordered-inner-en.png](lots-r8g-reordered-inner-en.png) | 1280 × 977 | 109,494 |
| lots r8g reordered inner zh | [lots-r8g-reordered-inner-zh.png](lots-r8g-reordered-inner-zh.png) | 1280 × 977 | 105,835 |
| lots r8g row buttons cover en | [lots-r8g-row-buttons-cover-en.png](lots-r8g-row-buttons-cover-en.png) | 720 × 1752 | 115,120 |
| lots r8g row buttons cover zh | [lots-r8g-row-buttons-cover-zh.png](lots-r8g-row-buttons-cover-zh.png) | 720 × 1752 | 109,283 |
| lots r8g row buttons inner en | [lots-r8g-row-buttons-inner-en.png](lots-r8g-row-buttons-inner-en.png) | 1280 × 977 | 109,945 |
| lots r8g row buttons inner zh | [lots-r8g-row-buttons-inner-zh.png](lots-r8g-row-buttons-inner-zh.png) | 1280 × 977 | 106,474 |

## Detail chart crosshair and swipe settle (before vs after) — 25 PNGs

| Capture | PNG | Pixels | Bytes |
| --- | --- | ---: | ---: |
| chart r8g after crosshair 1m cover en | [chart-r8g-after-crosshair-1m-cover-en.png](chart-r8g-after-crosshair-1m-cover-en.png) | 720 × 1752 | 191,592 |
| chart r8g after crosshair history cover zh | [chart-r8g-after-crosshair-history-cover-zh.png](chart-r8g-after-crosshair-history-cover-zh.png) | 720 × 1752 | 193,730 |
| chart r8g after crosshair history inner zh | [chart-r8g-after-crosshair-history-inner-zh.png](chart-r8g-after-crosshair-history-inner-zh.png) | 1280 × 977 | 131,535 |
| chart r8g after crosshair today cover en | [chart-r8g-after-crosshair-today-cover-en.png](chart-r8g-after-crosshair-today-cover-en.png) | 720 × 1752 | 202,741 |
| chart r8g after crosshair today cover zh | [chart-r8g-after-crosshair-today-cover-zh.png](chart-r8g-after-crosshair-today-cover-zh.png) | 720 × 1752 | 189,370 |
| chart r8g after crosshair today inner en | [chart-r8g-after-crosshair-today-inner-en.png](chart-r8g-after-crosshair-today-inner-en.png) | 1280 × 977 | 131,530 |
| chart r8g after crosshair today inner zh | [chart-r8g-after-crosshair-today-inner-zh.png](chart-r8g-after-crosshair-today-inner-zh.png) | 1280 × 977 | 128,136 |
| chart r8g after scrub history cover | [chart-r8g-after-scrub-history-cover.png](chart-r8g-after-scrub-history-cover.png) | 720 × 1752 | 193,730 |
| chart r8g after swipe mid cover | [chart-r8g-after-swipe-mid-cover.png](chart-r8g-after-swipe-mid-cover.png) | 720 × 1752 | 201,840 |
| chart r8g after swipe mid inner | [chart-r8g-after-swipe-mid-inner.png](chart-r8g-after-swipe-mid-inner.png) | 1280 × 977 | 128,504 |
| chart r8g after swipe settled cover | [chart-r8g-after-swipe-settled-cover.png](chart-r8g-after-swipe-settled-cover.png) | 720 × 1752 | 200,115 |
| chart r8g after swipe settled inner | [chart-r8g-after-swipe-settled-inner.png](chart-r8g-after-swipe-settled-inner.png) | 1280 × 977 | 130,237 |
| chart r8g after swipe tail cover | [chart-r8g-after-swipe-tail-cover.png](chart-r8g-after-swipe-tail-cover.png) | 720 × 1752 | 198,744 |
| chart r8g before crosshair 1m cover en | [chart-r8g-before-crosshair-1m-cover-en.png](chart-r8g-before-crosshair-1m-cover-en.png) | 720 × 1752 | 188,441 |
| chart r8g before crosshair history cover zh | [chart-r8g-before-crosshair-history-cover-zh.png](chart-r8g-before-crosshair-history-cover-zh.png) | 720 × 1752 | 196,266 |
| chart r8g before crosshair history inner zh | [chart-r8g-before-crosshair-history-inner-zh.png](chart-r8g-before-crosshair-history-inner-zh.png) | 1280 × 977 | 130,078 |
| chart r8g before crosshair today cover en | [chart-r8g-before-crosshair-today-cover-en.png](chart-r8g-before-crosshair-today-cover-en.png) | 720 × 1752 | 199,833 |
| chart r8g before crosshair today cover zh | [chart-r8g-before-crosshair-today-cover-zh.png](chart-r8g-before-crosshair-today-cover-zh.png) | 720 × 1752 | 188,661 |
| chart r8g before crosshair today inner en | [chart-r8g-before-crosshair-today-inner-en.png](chart-r8g-before-crosshair-today-inner-en.png) | 1280 × 977 | 129,471 |
| chart r8g before crosshair today inner zh | [chart-r8g-before-crosshair-today-inner-zh.png](chart-r8g-before-crosshair-today-inner-zh.png) | 1280 × 977 | 126,244 |
| chart r8g before swipe mid cover | [chart-r8g-before-swipe-mid-cover.png](chart-r8g-before-swipe-mid-cover.png) | 720 × 1752 | 204,830 |
| chart r8g before swipe mid inner | [chart-r8g-before-swipe-mid-inner.png](chart-r8g-before-swipe-mid-inner.png) | 1280 × 977 | 129,636 |
| chart r8g before swipe settled cover | [chart-r8g-before-swipe-settled-cover.png](chart-r8g-before-swipe-settled-cover.png) | 720 × 1752 | 202,219 |
| chart r8g before swipe settled inner | [chart-r8g-before-swipe-settled-inner.png](chart-r8g-before-swipe-settled-inner.png) | 1280 × 977 | 131,490 |
| chart r8g before swipe tail cover | [chart-r8g-before-swipe-tail-cover.png](chart-r8g-before-swipe-tail-cover.png) | 720 × 1752 | 202,948 |

## 2×2 widget before (`f497711`) — 30 PNGs

| Capture | PNG | Pixels | Bytes |
| --- | --- | ---: | ---: |
| before 2x2 132x200 overnight en dark | [before-2x2-132x200-overnight-en-dark.png](before-2x2-132x200-overnight-en-dark.png) | 347 × 525 | 37,742 |
| before 2x2 132x200 overnight zh light | [before-2x2-132x200-overnight-zh-light.png](before-2x2-132x200-overnight-zh-light.png) | 347 × 525 | 37,231 |
| before 2x2 132x240 overnight en dark | [before-2x2-132x240-overnight-en-dark.png](before-2x2-132x240-overnight-en-dark.png) | 347 × 630 | 38,364 |
| before 2x2 132x240 overnight zh light | [before-2x2-132x240-overnight-zh-light.png](before-2x2-132x240-overnight-zh-light.png) | 347 × 630 | 37,853 |
| before 2x2 152x240 overnight en dark | [before-2x2-152x240-overnight-en-dark.png](before-2x2-152x240-overnight-en-dark.png) | 399 × 630 | 43,501 |
| before 2x2 152x240 overnight zh light | [before-2x2-152x240-overnight-zh-light.png](before-2x2-152x240-overnight-zh-light.png) | 399 × 630 | 42,621 |
| before 2x2 168x260 overnight en dark | [before-2x2-168x260-overnight-en-dark.png](before-2x2-168x260-overnight-en-dark.png) | 441 × 683 | 47,868 |
| before 2x2 168x260 overnight zh light | [before-2x2-168x260-overnight-zh-light.png](before-2x2-168x260-overnight-zh-light.png) | 441 × 683 | 47,378 |
| before 2x2 196x300 overnight en dark | [before-2x2-196x300-overnight-en-dark.png](before-2x2-196x300-overnight-en-dark.png) | 515 × 788 | 54,864 |
| before 2x2 196x300 overnight zh light | [before-2x2-196x300-overnight-zh-light.png](before-2x2-196x300-overnight-zh-light.png) | 515 × 788 | 54,308 |
| before 2x2 220x360 overnight en dark | [before-2x2-220x360-overnight-en-dark.png](before-2x2-220x360-overnight-en-dark.png) | 578 × 945 | 61,452 |
| before 2x2 220x360 overnight zh light | [before-2x2-220x360-overnight-zh-light.png](before-2x2-220x360-overnight-zh-light.png) | 578 × 945 | 60,903 |
| before 2x2 cover 4x5 overnight en dark | [before-2x2-cover-4x5-overnight-en-dark.png](before-2x2-cover-4x5-overnight-en-dark.png) | 399 × 473 | 42,426 |
| before 2x2 cover 4x5 overnight zh light | [before-2x2-cover-4x5-overnight-zh-light.png](before-2x2-cover-4x5-overnight-zh-light.png) | 399 × 473 | 41,486 |
| before 2x2 cover overnight en dark | [before-2x2-cover-overnight-en-dark.png](before-2x2-cover-overnight-en-dark.png) | 347 × 368 | 34,714 |
| before 2x2 cover overnight zh light | [before-2x2-cover-overnight-zh-light.png](before-2x2-cover-overnight-zh-light.png) | 347 × 368 | 34,298 |
| before 2x2 fold cover 272x234 overnight en dark | [before-2x2-fold-cover-272x234-overnight-en-dark.png](before-2x2-fold-cover-272x234-overnight-en-dark.png) | 714 × 614 | 60,844 |
| before 2x2 fold cover 272x234 overnight zh light | [before-2x2-fold-cover-272x234-overnight-zh-light.png](before-2x2-fold-cover-272x234-overnight-zh-light.png) | 714 × 614 | 60,537 |
| before 2x2 fold cover 272x234 regular en dark | [before-2x2-fold-cover-272x234-regular-en-dark.png](before-2x2-fold-cover-272x234-regular-en-dark.png) | 714 × 614 | 48,304 |
| before 2x2 fold cover 272x234 regular zh light | [before-2x2-fold-cover-272x234-regular-zh-light.png](before-2x2-fold-cover-272x234-regular-zh-light.png) | 714 × 614 | 47,709 |
| before 2x2 fold inner 257x217 overnight en dark | [before-2x2-fold-inner-257x217-overnight-en-dark.png](before-2x2-fold-inner-257x217-overnight-en-dark.png) | 675 × 570 | 57,707 |
| before 2x2 fold inner 257x217 overnight zh light | [before-2x2-fold-inner-257x217-overnight-zh-light.png](before-2x2-fold-inner-257x217-overnight-zh-light.png) | 675 × 570 | 57,438 |
| before 2x2 fold inner 257x217 regular en dark | [before-2x2-fold-inner-257x217-regular-en-dark.png](before-2x2-fold-inner-257x217-regular-en-dark.png) | 675 × 570 | 45,793 |
| before 2x2 fold inner 257x217 regular zh light | [before-2x2-fold-inner-257x217-regular-zh-light.png](before-2x2-fold-inner-257x217-regular-zh-light.png) | 675 × 570 | 45,262 |
| before 2x2 inner landscape overnight en dark | [before-2x2-inner-landscape-overnight-en-dark.png](before-2x2-inner-landscape-overnight-en-dark.png) | 515 × 410 | 45,334 |
| before 2x2 inner landscape overnight zh light | [before-2x2-inner-landscape-overnight-zh-light.png](before-2x2-inner-landscape-overnight-zh-light.png) | 515 × 410 | 44,874 |
| before 2x2 inner portrait overnight en dark | [before-2x2-inner-portrait-overnight-en-dark.png](before-2x2-inner-portrait-overnight-en-dark.png) | 441 × 525 | 45,898 |
| before 2x2 inner portrait overnight zh light | [before-2x2-inner-portrait-overnight-zh-light.png](before-2x2-inner-portrait-overnight-zh-light.png) | 441 × 525 | 45,190 |
| before 2x2 reference overnight en dark | [before-2x2-reference-overnight-en-dark.png](before-2x2-reference-overnight-en-dark.png) | 441 × 425 | 44,817 |
| before 2x2 reference overnight zh light | [before-2x2-reference-overnight-zh-light.png](before-2x2-reference-overnight-zh-light.png) | 441 × 425 | 44,340 |

## 2×2 widget after (`8f8b8c5`) — 32 PNGs

| Capture | PNG | Pixels | Bytes |
| --- | --- | ---: | ---: |
| after 2x2 132x200 overnight en dark | [after-2x2-132x200-overnight-en-dark.png](after-2x2-132x200-overnight-en-dark.png) | 347 × 525 | 37,742 |
| after 2x2 132x200 overnight zh light | [after-2x2-132x200-overnight-zh-light.png](after-2x2-132x200-overnight-zh-light.png) | 347 × 525 | 37,231 |
| after 2x2 132x240 overnight en dark | [after-2x2-132x240-overnight-en-dark.png](after-2x2-132x240-overnight-en-dark.png) | 347 × 630 | 38,364 |
| after 2x2 132x240 overnight zh light | [after-2x2-132x240-overnight-zh-light.png](after-2x2-132x240-overnight-zh-light.png) | 347 × 630 | 37,853 |
| after 2x2 152x240 overnight en dark | [after-2x2-152x240-overnight-en-dark.png](after-2x2-152x240-overnight-en-dark.png) | 399 × 630 | 43,501 |
| after 2x2 152x240 overnight zh light | [after-2x2-152x240-overnight-zh-light.png](after-2x2-152x240-overnight-zh-light.png) | 399 × 630 | 42,621 |
| after 2x2 168x260 overnight en dark | [after-2x2-168x260-overnight-en-dark.png](after-2x2-168x260-overnight-en-dark.png) | 441 × 683 | 47,868 |
| after 2x2 168x260 overnight zh light | [after-2x2-168x260-overnight-zh-light.png](after-2x2-168x260-overnight-zh-light.png) | 441 × 683 | 47,378 |
| after 2x2 196x300 overnight en dark | [after-2x2-196x300-overnight-en-dark.png](after-2x2-196x300-overnight-en-dark.png) | 515 × 788 | 55,009 |
| after 2x2 196x300 overnight zh light | [after-2x2-196x300-overnight-zh-light.png](after-2x2-196x300-overnight-zh-light.png) | 515 × 788 | 54,389 |
| after 2x2 220x360 overnight en dark | [after-2x2-220x360-overnight-en-dark.png](after-2x2-220x360-overnight-en-dark.png) | 578 × 945 | 62,175 |
| after 2x2 220x360 overnight zh light | [after-2x2-220x360-overnight-zh-light.png](after-2x2-220x360-overnight-zh-light.png) | 578 × 945 | 61,819 |
| after 2x2 cover 4x5 overnight en dark | [after-2x2-cover-4x5-overnight-en-dark.png](after-2x2-cover-4x5-overnight-en-dark.png) | 399 × 473 | 42,426 |
| after 2x2 cover 4x5 overnight zh light | [after-2x2-cover-4x5-overnight-zh-light.png](after-2x2-cover-4x5-overnight-zh-light.png) | 399 × 473 | 41,486 |
| after 2x2 cover overnight en dark | [after-2x2-cover-overnight-en-dark.png](after-2x2-cover-overnight-en-dark.png) | 347 × 368 | 34,714 |
| after 2x2 cover overnight zh light | [after-2x2-cover-overnight-zh-light.png](after-2x2-cover-overnight-zh-light.png) | 347 × 368 | 34,298 |
| after 2x2 fold cover 272x234 overnight en dark | [after-2x2-fold-cover-272x234-overnight-en-dark.png](after-2x2-fold-cover-272x234-overnight-en-dark.png) | 714 × 614 | 71,789 |
| after 2x2 fold cover 272x234 overnight zh light | [after-2x2-fold-cover-272x234-overnight-zh-light.png](after-2x2-fold-cover-272x234-overnight-zh-light.png) | 714 × 614 | 71,472 |
| after 2x2 fold cover 272x234 regular en dark | [after-2x2-fold-cover-272x234-regular-en-dark.png](after-2x2-fold-cover-272x234-regular-en-dark.png) | 714 × 614 | 57,231 |
| after 2x2 fold cover 272x234 regular zh light | [after-2x2-fold-cover-272x234-regular-zh-light.png](after-2x2-fold-cover-272x234-regular-zh-light.png) | 714 × 614 | 56,384 |
| after 2x2 fold cover stress4digit en dark | [after-2x2-fold-cover-stress4digit-en-dark.png](after-2x2-fold-cover-stress4digit-en-dark.png) | 714 × 614 | 68,681 |
| after 2x2 fold inner 257x217 overnight en dark | [after-2x2-fold-inner-257x217-overnight-en-dark.png](after-2x2-fold-inner-257x217-overnight-en-dark.png) | 675 × 570 | 67,059 |
| after 2x2 fold inner 257x217 overnight zh light | [after-2x2-fold-inner-257x217-overnight-zh-light.png](after-2x2-fold-inner-257x217-overnight-zh-light.png) | 675 × 570 | 66,748 |
| after 2x2 fold inner 257x217 regular en dark | [after-2x2-fold-inner-257x217-regular-en-dark.png](after-2x2-fold-inner-257x217-regular-en-dark.png) | 675 × 570 | 53,746 |
| after 2x2 fold inner 257x217 regular zh light | [after-2x2-fold-inner-257x217-regular-zh-light.png](after-2x2-fold-inner-257x217-regular-zh-light.png) | 675 × 570 | 52,810 |
| after 2x2 fold inner stress4digit en dark | [after-2x2-fold-inner-stress4digit-en-dark.png](after-2x2-fold-inner-stress4digit-en-dark.png) | 675 × 570 | 64,638 |
| after 2x2 inner landscape overnight en dark | [after-2x2-inner-landscape-overnight-en-dark.png](after-2x2-inner-landscape-overnight-en-dark.png) | 515 × 410 | 48,201 |
| after 2x2 inner landscape overnight zh light | [after-2x2-inner-landscape-overnight-zh-light.png](after-2x2-inner-landscape-overnight-zh-light.png) | 515 × 410 | 47,577 |
| after 2x2 inner portrait overnight en dark | [after-2x2-inner-portrait-overnight-en-dark.png](after-2x2-inner-portrait-overnight-en-dark.png) | 441 × 525 | 46,613 |
| after 2x2 inner portrait overnight zh light | [after-2x2-inner-portrait-overnight-zh-light.png](after-2x2-inner-portrait-overnight-zh-light.png) | 441 × 525 | 45,856 |
| after 2x2 reference overnight en dark | [after-2x2-reference-overnight-en-dark.png](after-2x2-reference-overnight-en-dark.png) | 441 × 425 | 45,659 |
| after 2x2 reference overnight zh light | [after-2x2-reference-overnight-zh-light.png](after-2x2-reference-overnight-zh-light.png) | 441 × 425 | 45,042 |
