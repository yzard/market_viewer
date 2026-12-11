# Market Viewer 0.1.9 — Round 8h Evidence Manifest

Implementation `1e092a2` follows round 8h design spec `9bc724a` (`docs/design/round8h-crosshair-axis-overlap.md`) on base `53aba5d` (round 8g). Version remains `0.1.9` (`versionCode = 10`).

All captures were produced on the API 35 Pixel 6 Docker emulator (`America/New_York`, 420 dpi, Dark theme) at Fold cover (`345 × 840 dp`) and inner (`1100 × 840 dp`) widths, zh and en.

- **Total PNGs:** 52 (all `< 300,000` bytes; largest is `chart-r8h-after-crosshair-history-cover-en.png` at `207,469` bytes).
- **Crosshair before baselines (24 PNGs: 12 full + 12 3× zooms):** Built and captured from untouched production source at `53aba5d` via a temporary detached git worktree, holding the crosshair at the exact same `xFraction` from `positions.tsv`.
- **Crosshair after captures (24 PNGs: 12 full + 12 3× zooms):** Built and captured from `1e092a2` via `ChartCrosshairAndSwipeTest#crosshairNeverCoversAxisTick`.
- **Merged-lots evidence images (4 PNGs):** Composed with `docs/design/mockups/round8h/compose_merged_evidence.py` from the verified round 8g captures (`lots-r8g-edit-multilot-*` and `lots-r8g-pnl-merged-*`), with font auto-fit fixing the `cover-zh` calculation-card right-edge clipping and per-language P&L crop alignment fixing `cover-en`.

## Build, tests, and idle frames

- **Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,119,373` bytes
  - SHA-256: `0c62126d0cf24e392a900848ad1b82879f9034841888bda73b79e87055fe5904`
- **Unit tests:** `155 / 155` passed (`0` failed, `0` skipped)
- **Connected Android tests:** `69 / 69` passed (`0` failed, `0` skipped)
- **Separate instrumentation checks:** `3 / 3` passed (Exact alarm access `1/1`, Idle redraw `1/1`, Chinese system locale `1/1`)
- **Android Lint:** `0` errors, `84` warnings

| Idle screen | Rendered frames | Sample (ms) |
| --- | ---: | ---: |
| `list` | 0 | 8000 |
| `detail` | 0 | 8000 |
| `detail-after-scrub` | 0 | 8000 |
| `detail-expanded` | 0 | 8000 |
| `pnl` | 0 | 8000 |
| `positions` | 0 | 8000 |

## After-shot crosshair semantics (`positions.tsv`)

| Page | Viewport | Locale | `xFraction` | Chip text | Hidden tick | Visible ticks |
| --- | --- | --- | ---: | ---: | ---: | --- |
| `today` | `cover` | `zh` | `0.524949` | `137.96` | `138.26` | `145.87,142.06,134.45` |
| `history` | `cover` | `zh` | `0.651889` | `139.27` | `138.53` | `141.60,135.47,132.40` |
| `1m` | `cover` | `zh` | `0.058619` | `133.50` | `133.67` | `139.00,136.33,131.00` |
| `today` | `cover` | `en` | `0.524949` | `137.96` | `138.26` | `145.87,142.06,134.45` |
| `history` | `cover` | `en` | `0.651889` | `139.27` | `138.53` | `141.60,135.47,132.40` |
| `1m` | `cover` | `en` | `0.058619` | `133.50` | `133.67` | `139.00,136.33,131.00` |
| `today` | `inner` | `zh` | `0.572761` | `137.96` | `138.26` | `145.87,142.06,134.45` |
| `history` | `inner` | `zh` | `0.711262` | `139.27` | `138.53` | `141.60,135.47,132.40` |
| `1m` | `inner` | `zh` | `0.064531` | `133.50` | `133.67` | `139.00,136.33,131.00` |
| `today` | `inner` | `en` | `0.572761` | `137.96` | `138.26` | `145.87,142.06,134.45` |
| `history` | `inner` | `en` | `0.711262` | `139.27` | `138.53` | `141.60,135.47,132.40` |
| `1m` | `inner` | `en` | `0.064531` | `133.50` | `133.67` | `139.00,136.33,131.00` |

## Crosshair before/after captures — 48 PNGs (24 full + 24 3× nearest-neighbour zooms)

| Capture | PNG | Pixels | Bytes |
| --- | --- | ---: | ---: |
| chart r8h after crosshair 1m cover en zoom | [chart-r8h-after-crosshair-1m-cover-en-zoom.png](chart-r8h-after-crosshair-1m-cover-en-zoom.png) | 504 × 630 | 5,721 |
| chart r8h after crosshair 1m cover en | [chart-r8h-after-crosshair-1m-cover-en.png](chart-r8h-after-crosshair-1m-cover-en.png) | 720 × 1752 | 191,138 |
| chart r8h after crosshair 1m cover zh zoom | [chart-r8h-after-crosshair-1m-cover-zh-zoom.png](chart-r8h-after-crosshair-1m-cover-zh-zoom.png) | 504 × 630 | 5,721 |
| chart r8h after crosshair 1m cover zh | [chart-r8h-after-crosshair-1m-cover-zh.png](chart-r8h-after-crosshair-1m-cover-zh.png) | 720 × 1752 | 178,520 |
| chart r8h after crosshair 1m inner en zoom | [chart-r8h-after-crosshair-1m-inner-en-zoom.png](chart-r8h-after-crosshair-1m-inner-en-zoom.png) | 504 × 630 | 4,139 |
| chart r8h after crosshair 1m inner en | [chart-r8h-after-crosshair-1m-inner-en.png](chart-r8h-after-crosshair-1m-inner-en.png) | 1280 × 977 | 120,666 |
| chart r8h after crosshair 1m inner zh zoom | [chart-r8h-after-crosshair-1m-inner-zh-zoom.png](chart-r8h-after-crosshair-1m-inner-zh-zoom.png) | 504 × 630 | 4,139 |
| chart r8h after crosshair 1m inner zh | [chart-r8h-after-crosshair-1m-inner-zh.png](chart-r8h-after-crosshair-1m-inner-zh.png) | 1280 × 977 | 115,654 |
| chart r8h after crosshair history cover en zoom | [chart-r8h-after-crosshair-history-cover-en-zoom.png](chart-r8h-after-crosshair-history-cover-en-zoom.png) | 471 × 630 | 7,761 |
| chart r8h after crosshair history cover en | [chart-r8h-after-crosshair-history-cover-en.png](chart-r8h-after-crosshair-history-cover-en.png) | 720 × 1752 | 207,469 |
| chart r8h after crosshair history cover zh zoom | [chart-r8h-after-crosshair-history-cover-zh-zoom.png](chart-r8h-after-crosshair-history-cover-zh-zoom.png) | 471 × 630 | 7,761 |
| chart r8h after crosshair history cover zh | [chart-r8h-after-crosshair-history-cover-zh.png](chart-r8h-after-crosshair-history-cover-zh.png) | 720 × 1752 | 195,836 |
| chart r8h after crosshair history inner en zoom | [chart-r8h-after-crosshair-history-inner-en-zoom.png](chart-r8h-after-crosshair-history-inner-en-zoom.png) | 471 × 630 | 7,741 |
| chart r8h after crosshair history inner en | [chart-r8h-after-crosshair-history-inner-en.png](chart-r8h-after-crosshair-history-inner-en.png) | 1280 × 977 | 134,344 |
| chart r8h after crosshair history inner zh zoom | [chart-r8h-after-crosshair-history-inner-zh-zoom.png](chart-r8h-after-crosshair-history-inner-zh-zoom.png) | 471 × 630 | 7,741 |
| chart r8h after crosshair history inner zh | [chart-r8h-after-crosshair-history-inner-zh.png](chart-r8h-after-crosshair-history-inner-zh.png) | 1280 × 977 | 131,289 |
| chart r8h after crosshair today cover en zoom | [chart-r8h-after-crosshair-today-cover-en-zoom.png](chart-r8h-after-crosshair-today-cover-en-zoom.png) | 471 × 630 | 7,721 |
| chart r8h after crosshair today cover en | [chart-r8h-after-crosshair-today-cover-en.png](chart-r8h-after-crosshair-today-cover-en.png) | 720 × 1752 | 202,855 |
| chart r8h after crosshair today cover zh zoom | [chart-r8h-after-crosshair-today-cover-zh-zoom.png](chart-r8h-after-crosshair-today-cover-zh-zoom.png) | 471 × 630 | 7,721 |
| chart r8h after crosshair today cover zh | [chart-r8h-after-crosshair-today-cover-zh.png](chart-r8h-after-crosshair-today-cover-zh.png) | 720 × 1752 | 189,209 |
| chart r8h after crosshair today inner en zoom | [chart-r8h-after-crosshair-today-inner-en-zoom.png](chart-r8h-after-crosshair-today-inner-en-zoom.png) | 471 × 630 | 7,874 |
| chart r8h after crosshair today inner en | [chart-r8h-after-crosshair-today-inner-en.png](chart-r8h-after-crosshair-today-inner-en.png) | 1280 × 977 | 132,763 |
| chart r8h after crosshair today inner zh zoom | [chart-r8h-after-crosshair-today-inner-zh-zoom.png](chart-r8h-after-crosshair-today-inner-zh-zoom.png) | 471 × 630 | 7,871 |
| chart r8h after crosshair today inner zh | [chart-r8h-after-crosshair-today-inner-zh.png](chart-r8h-after-crosshair-today-inner-zh.png) | 1280 × 977 | 129,388 |
| chart r8h before crosshair 1m cover en zoom | [chart-r8h-before-crosshair-1m-cover-en-zoom.png](chart-r8h-before-crosshair-1m-cover-en-zoom.png) | 504 × 630 | 5,754 |
| chart r8h before crosshair 1m cover en | [chart-r8h-before-crosshair-1m-cover-en.png](chart-r8h-before-crosshair-1m-cover-en.png) | 720 × 1752 | 191,209 |
| chart r8h before crosshair 1m cover zh zoom | [chart-r8h-before-crosshair-1m-cover-zh-zoom.png](chart-r8h-before-crosshair-1m-cover-zh-zoom.png) | 504 × 630 | 5,753 |
| chart r8h before crosshair 1m cover zh | [chart-r8h-before-crosshair-1m-cover-zh.png](chart-r8h-before-crosshair-1m-cover-zh.png) | 720 × 1752 | 178,375 |
| chart r8h before crosshair 1m inner en zoom | [chart-r8h-before-crosshair-1m-inner-en-zoom.png](chart-r8h-before-crosshair-1m-inner-en-zoom.png) | 504 × 630 | 4,145 |
| chart r8h before crosshair 1m inner en | [chart-r8h-before-crosshair-1m-inner-en.png](chart-r8h-before-crosshair-1m-inner-en.png) | 1280 × 977 | 120,590 |
| chart r8h before crosshair 1m inner zh zoom | [chart-r8h-before-crosshair-1m-inner-zh-zoom.png](chart-r8h-before-crosshair-1m-inner-zh-zoom.png) | 504 × 630 | 4,145 |
| chart r8h before crosshair 1m inner zh | [chart-r8h-before-crosshair-1m-inner-zh.png](chart-r8h-before-crosshair-1m-inner-zh.png) | 1280 × 977 | 115,663 |
| chart r8h before crosshair history cover en zoom | [chart-r8h-before-crosshair-history-cover-en-zoom.png](chart-r8h-before-crosshair-history-cover-en-zoom.png) | 471 × 630 | 8,823 |
| chart r8h before crosshair history cover en | [chart-r8h-before-crosshair-history-cover-en.png](chart-r8h-before-crosshair-history-cover-en.png) | 720 × 1752 | 206,694 |
| chart r8h before crosshair history cover zh zoom | [chart-r8h-before-crosshair-history-cover-zh-zoom.png](chart-r8h-before-crosshair-history-cover-zh-zoom.png) | 471 × 630 | 8,823 |
| chart r8h before crosshair history cover zh | [chart-r8h-before-crosshair-history-cover-zh.png](chart-r8h-before-crosshair-history-cover-zh.png) | 720 × 1752 | 194,939 |
| chart r8h before crosshair history inner en zoom | [chart-r8h-before-crosshair-history-inner-en-zoom.png](chart-r8h-before-crosshair-history-inner-en-zoom.png) | 471 × 630 | 8,731 |
| chart r8h before crosshair history inner en | [chart-r8h-before-crosshair-history-inner-en.png](chart-r8h-before-crosshair-history-inner-en.png) | 1280 × 977 | 133,839 |
| chart r8h before crosshair history inner zh zoom | [chart-r8h-before-crosshair-history-inner-zh-zoom.png](chart-r8h-before-crosshair-history-inner-zh-zoom.png) | 471 × 630 | 8,731 |
| chart r8h before crosshair history inner zh | [chart-r8h-before-crosshair-history-inner-zh.png](chart-r8h-before-crosshair-history-inner-zh.png) | 1280 × 977 | 130,881 |
| chart r8h before crosshair today cover en zoom | [chart-r8h-before-crosshair-today-cover-en-zoom.png](chart-r8h-before-crosshair-today-cover-en-zoom.png) | 471 × 630 | 7,071 |
| chart r8h before crosshair today cover en | [chart-r8h-before-crosshair-today-cover-en.png](chart-r8h-before-crosshair-today-cover-en.png) | 720 × 1752 | 202,027 |
| chart r8h before crosshair today cover zh zoom | [chart-r8h-before-crosshair-today-cover-zh-zoom.png](chart-r8h-before-crosshair-today-cover-zh-zoom.png) | 471 × 630 | 7,071 |
| chart r8h before crosshair today cover zh | [chart-r8h-before-crosshair-today-cover-zh.png](chart-r8h-before-crosshair-today-cover-zh.png) | 720 × 1752 | 188,295 |
| chart r8h before crosshair today inner en zoom | [chart-r8h-before-crosshair-today-inner-en-zoom.png](chart-r8h-before-crosshair-today-inner-en-zoom.png) | 471 × 630 | 7,181 |
| chart r8h before crosshair today inner en | [chart-r8h-before-crosshair-today-inner-en.png](chart-r8h-before-crosshair-today-inner-en.png) | 1280 × 977 | 132,213 |
| chart r8h before crosshair today inner zh zoom | [chart-r8h-before-crosshair-today-inner-zh-zoom.png](chart-r8h-before-crosshair-today-inner-zh-zoom.png) | 471 × 630 | 7,182 |
| chart r8h before crosshair today inner zh | [chart-r8h-before-crosshair-today-inner-zh.png](chart-r8h-before-crosshair-today-inner-zh.png) | 1280 × 977 | 128,970 |

## Merged-lots evidence images — 4 PNGs

Verified against `LotsTest.kt`, `LotTableDeviceTest.kt`, and the rendered app captures: NVDA lots `115.00 × 100` (split-adjusted from `10 @ 1150.0`, 2024-06-03), `118.00 × 40` (2025-03-14), `180.00 × 20` (2026-02-10) -> `160` shares; `(11,500 + 4,720 + 3,600) / 160 = 19,820 / 160 = 123.875 -> $123.88` (HALF_UP); earliest open date `2024/06/03` (`Jun 3, 2024`).

| Capture | PNG | Pixels | Bytes |
| --- | --- | ---: | ---: |
| lots r8h merged evidence cover en | [lots-r8h-merged-evidence-cover-en.png](lots-r8h-merged-evidence-cover-en.png) | 720 × 1576 | 59,682 |
| lots r8h merged evidence cover zh | [lots-r8h-merged-evidence-cover-zh.png](lots-r8h-merged-evidence-cover-zh.png) | 720 × 1556 | 61,852 |
| lots r8h merged evidence inner en | [lots-r8h-merged-evidence-inner-en.png](lots-r8h-merged-evidence-inner-en.png) | 1748 × 745 | 51,038 |
| lots r8h merged evidence inner zh | [lots-r8h-merged-evidence-inner-zh.png](lots-r8h-merged-evidence-inner-zh.png) | 1748 × 745 | 53,133 |
