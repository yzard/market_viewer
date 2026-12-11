# Market Viewer 0.1.9 — Round 8k Inner Watchlist Pane Width Evidence Manifest

Implementation commit `eeac0c7` follows round 8k design `1784cb3` (`docs/design/round8k-pane-width.md`) on base `1467bcd` (round 8j). Version remains `0.1.9` (`versionCode = 10`).

All captures were produced on the API 35 Pixel 6 Docker emulator (`America/New_York`, 420 dpi / `density = 2.625`, Dark theme, airplane mode, deterministic fictional fixture via `FixtureApplication.testSource` — never touching real holdings or real app data). `before` shots were captured from a throw-away `git worktree` at `1467bcd` (removed afterwards); `after` shots were captured from `eeac0c7`.

- **Total screenshots in repo:** `70` PNGs (`32` before + `32` after + `6` after-only extras: 4 × `fs1.3` + 2 × `cover`).
- **Side-by-side comparison PNGs (in `~/market_viewer_notes/v0.1.9-pane-width/`):** `4` PNGs (`pane-width-r8k-compare-{portrait,landscape}-{zh,en}.png`, each `< 300 KB`).

## Build, tests, lint, and idle frames

- **Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,133,695` bytes
  - SHA-256: `f809cd2fcb9c7da3aa286ca9247a6d17523300bf69368fdefcb5171877f71875`
- **Unit tests (`./build_android.sh verify`):** `174 / 174` passed (`0` failed, `0` skipped; includes updated `WatchlistLayoutTest#windowBoundsAndFoldPostureSelectSidebarWidth` and new `sidebarRowGrowsOnlyForMeasuredContent`)
- **Connected Android tests (`./build_android.sh instrumented-test`):** `84 / 84` passed (`0` failed, `0` skipped; includes `PaneWidthDeviceTest` 3/3 and `PaneWidthFormulaDeviceTest` 1/1)
- **Separate instrumentation checks:** `3 / 3` passed (Exact alarm access `1/1`, Idle redraw `1/1`, Chinese system locale `1/1`)
- **Android Lint:** `0` errors, `84` warnings (unchanged from round 8j)

| Idle screen | Rendered frames | Sample (ms) |
| --- | ---: | ---: |
| `list` | 0 | 8000 |
| `detail` | 0 | 8000 |
| `detail-after-scrub` | 0 | 8000 |
| `detail-expanded` | 0 | 8001 |
| `pnl` | 0 | 8000 |
| `positions` | 0 | 8000 |

## Device-measured `SidebarNeeds` (Pixel 6 API 35, 420 dpi)

| fontScale | Lang | `symbolLine` (dp) | `price` (dp) | `change` (dp) | `line` (dp) | 840 width / spark | 1100 width / spark | 704 width / spark | 932 width / spark |
| ---: | --- | ---: | ---: | ---: | ---: | --- | --- | --- | --- |
| `1.0` | `zh` | `107.95` | `59.43` | `49.52` | `253.33` | `256 / 28 dp` | `300 / 60 dp` | `256 / 28 dp` | `280 / 52 dp` |
| `1.0` | `en` | `110.62` | `59.43` | `49.52` | `256.38` | `264 / 33 dp` | `300 / 60 dp` | `264 / 33 dp` | `280 / 49 dp` |
| `1.3` | `zh` | `131.19` | `73.90` | `66.29` | `318.86` | `320 / 57 dp` | `320 / 57 dp` | `316 / 53 dp` | `320 / 57 dp` |
| `1.3` | `en` | `135.38` | `73.90` | `66.29` | `323.05` | `328 / 60 dp` | `328 / 60 dp` | `316 / 49 dp` | `328 / 60 dp` |

## Measured Left-Pane Width Summary (Before vs After)

| Config | Window (dp) | Lang | fontScale | Before (dp / px / %) | After (dp / px / %) | Delta | Sparkline (after) |
| --- | --- | --- | ---: | --- | --- | --- | ---: |
| Inner portrait (emulator) | 840×1100 | zh | 1.0 | 324.19 dp / 851 px / 38.59% | 256.00 dp / 672 px / 30.48% | −68.19 dp (−8.11 pp) | 28 dp |
| Inner portrait (emulator) | 840×1100 | en | 1.0 | 324.19 dp / 851 px / 38.59% | 264.00 dp / 693 px / 31.43% | −60.19 dp (−7.16 pp) | 33 dp |
| Inner landscape (emulator) | 1100×840 | zh | 1.0 | 360.00 dp / 945 px / 32.72% | 300.19 dp / 788 px / 27.29% | −59.81 dp (−5.43 pp) | 60 dp |
| Inner landscape (emulator) | 1100×840 | en | 1.0 | 360.00 dp / 945 px / 32.72% | 300.19 dp / 788 px / 27.29% | −59.81 dp (−5.43 pp) | 60 dp |
| Fold 8 portrait (420 dpi) | 704×932 | zh | 1.0 | 304.00 dp / 798 px / 43.18% | 256.00 dp / 672 px / 36.36% | −48.00 dp (−6.82 pp) | 28 dp |
| Fold 8 portrait (420 dpi) | 704×932 | en | 1.0 | 304.00 dp / 798 px / 43.18% | 264.00 dp / 693 px / 37.50% | −40.00 dp (−5.68 pp) | 33 dp |
| Fold 8 landscape (420 dpi) | 932×704 | zh | 1.0 | 324.19 dp / 851 px / 34.78% | 280.00 dp / 735 px / 30.04% | −44.19 dp (−4.74 pp) | 52 dp |
| Fold 8 landscape (420 dpi) | 932×704 | en | 1.0 | 324.19 dp / 851 px / 34.78% | 280.00 dp / 735 px / 30.04% | −44.19 dp (−4.74 pp) | 49 dp |
| Inner portrait (fs 1.3) | 840×1100 | zh | 1.3 | — (after-only) | 320.00 dp / 840 px / 38.10% | — | 57 dp |
| Inner portrait (fs 1.3) | 840×1100 | en | 1.3 | — (after-only) | 328.00 dp / 861 px / 39.05% | — | 60 dp |
| Inner landscape (fs 1.3) | 1100×840 | zh | 1.3 | — (after-only) | 320.00 dp / 840 px / 29.09% | — | 57 dp |
| Inner landscape (fs 1.3) | 1100×840 | en | 1.3 | — (after-only) | 328.00 dp / 861 px / 29.81% | — | 60 dp |
| Cover list (regression) | 345×840 | zh/en | 1.0 | — (unchanged) | 345.14 dp / 906 px / 100.00% | 0 dp | 60 dp |

## Screenshots (70 PNGs)

| # | File | Bytes | Phase | Config (dp) | fs | Lang | Left pane (dp) | Left pane (px / screen px) | % of screen | Sparkline (dp) |
|---:|---|---:|---|---|---:|---|---:|---|---:|---:|
| 1 | [pane-width-r8k-before-portrait-detail-regular-zh.png](pane-width-r8k-before-portrait-detail-regular-zh.png) | 167,734 | before | `portrait` (840x1100) | 1.0 | zh | 324.19 | 851.0 / 2205 | 38.59% | — |
| 2 | [pane-width-r8k-before-portrait-pnl-zh.png](pane-width-r8k-before-portrait-pnl-zh.png) | 131,935 | before | `portrait` (840x1100) | 1.0 | zh | 324.19 | 851.0 / 2205 | 38.59% | — |
| 3 | [pane-width-r8k-before-portrait-positions-zh.png](pane-width-r8k-before-portrait-positions-zh.png) | 88,420 | before | `portrait` (840x1100) | 1.0 | zh | 324.19 | 851.0 / 2205 | 38.59% | — |
| 4 | [pane-width-r8k-before-portrait-detail-regular-en.png](pane-width-r8k-before-portrait-detail-regular-en.png) | 169,728 | before | `portrait` (840x1100) | 1.0 | en | 324.19 | 851.0 / 2205 | 38.59% | — |
| 5 | [pane-width-r8k-before-portrait-pnl-en.png](pane-width-r8k-before-portrait-pnl-en.png) | 132,324 | before | `portrait` (840x1100) | 1.0 | en | 324.19 | 851.0 / 2205 | 38.59% | — |
| 6 | [pane-width-r8k-before-portrait-positions-en.png](pane-width-r8k-before-portrait-positions-en.png) | 92,615 | before | `portrait` (840x1100) | 1.0 | en | 324.19 | 851.0 / 2205 | 38.59% | — |
| 7 | [pane-width-r8k-before-portrait-detail-ah-zh.png](pane-width-r8k-before-portrait-detail-ah-zh.png) | 179,312 | before | `portrait` (840x1100) | 1.0 | zh | 324.19 | 851.0 / 2205 | 38.59% | — |
| 8 | [pane-width-r8k-before-portrait-detail-ah-en.png](pane-width-r8k-before-portrait-detail-ah-en.png) | 187,565 | before | `portrait` (840x1100) | 1.0 | en | 324.19 | 851.0 / 2205 | 38.59% | — |
| 9 | [pane-width-r8k-before-landscape-detail-regular-zh.png](pane-width-r8k-before-landscape-detail-regular-zh.png) | 153,312 | before | `landscape` (1100x840) | 1.0 | zh | 360.00 | 945.0 / 2888 | 32.72% | — |
| 10 | [pane-width-r8k-before-landscape-pnl-zh.png](pane-width-r8k-before-landscape-pnl-zh.png) | 148,936 | before | `landscape` (1100x840) | 1.0 | zh | 360.00 | 945.0 / 2888 | 32.72% | — |
| 11 | [pane-width-r8k-before-landscape-positions-zh.png](pane-width-r8k-before-landscape-positions-zh.png) | 92,857 | before | `landscape` (1100x840) | 1.0 | zh | 360.00 | 945.0 / 2888 | 32.72% | — |
| 12 | [pane-width-r8k-before-landscape-detail-regular-en.png](pane-width-r8k-before-landscape-detail-regular-en.png) | 153,663 | before | `landscape` (1100x840) | 1.0 | en | 360.00 | 945.0 / 2888 | 32.72% | — |
| 13 | [pane-width-r8k-before-landscape-pnl-en.png](pane-width-r8k-before-landscape-pnl-en.png) | 150,680 | before | `landscape` (1100x840) | 1.0 | en | 360.00 | 945.0 / 2888 | 32.72% | — |
| 14 | [pane-width-r8k-before-landscape-positions-en.png](pane-width-r8k-before-landscape-positions-en.png) | 96,299 | before | `landscape` (1100x840) | 1.0 | en | 360.00 | 945.0 / 2888 | 32.72% | — |
| 15 | [pane-width-r8k-before-landscape-detail-ah-zh.png](pane-width-r8k-before-landscape-detail-ah-zh.png) | 163,524 | before | `landscape` (1100x840) | 1.0 | zh | 360.00 | 945.0 / 2888 | 32.72% | — |
| 16 | [pane-width-r8k-before-landscape-detail-ah-en.png](pane-width-r8k-before-landscape-detail-ah-en.png) | 168,242 | before | `landscape` (1100x840) | 1.0 | en | 360.00 | 945.0 / 2888 | 32.72% | — |
| 17 | [pane-width-r8k-before-fold-portrait-detail-regular-zh.png](pane-width-r8k-before-fold-portrait-detail-regular-zh.png) | 191,815 | before | `fold-portrait` (704x932) | 1.0 | zh | 304.00 | 798.0 / 1848 | 43.18% | — |
| 18 | [pane-width-r8k-before-fold-portrait-pnl-zh.png](pane-width-r8k-before-fold-portrait-pnl-zh.png) | 162,403 | before | `fold-portrait` (704x932) | 1.0 | zh | 304.00 | 798.0 / 1848 | 43.18% | — |
| 19 | [pane-width-r8k-before-fold-portrait-positions-zh.png](pane-width-r8k-before-fold-portrait-positions-zh.png) | 110,761 | before | `fold-portrait` (704x932) | 1.0 | zh | 304.00 | 798.0 / 1848 | 43.18% | — |
| 20 | [pane-width-r8k-before-fold-portrait-detail-regular-en.png](pane-width-r8k-before-fold-portrait-detail-regular-en.png) | 198,443 | before | `fold-portrait` (704x932) | 1.0 | en | 304.00 | 798.0 / 1848 | 43.18% | — |
| 21 | [pane-width-r8k-before-fold-portrait-pnl-en.png](pane-width-r8k-before-fold-portrait-pnl-en.png) | 167,421 | before | `fold-portrait` (704x932) | 1.0 | en | 304.00 | 798.0 / 1848 | 43.18% | — |
| 22 | [pane-width-r8k-before-fold-portrait-positions-en.png](pane-width-r8k-before-fold-portrait-positions-en.png) | 115,443 | before | `fold-portrait` (704x932) | 1.0 | en | 304.00 | 798.0 / 1848 | 43.18% | — |
| 23 | [pane-width-r8k-before-fold-portrait-detail-ah-zh.png](pane-width-r8k-before-fold-portrait-detail-ah-zh.png) | 204,984 | before | `fold-portrait` (704x932) | 1.0 | zh | 304.00 | 798.0 / 1848 | 43.18% | — |
| 24 | [pane-width-r8k-before-fold-portrait-detail-ah-en.png](pane-width-r8k-before-fold-portrait-detail-ah-en.png) | 214,125 | before | `fold-portrait` (704x932) | 1.0 | en | 304.00 | 798.0 / 1848 | 43.18% | — |
| 25 | [pane-width-r8k-before-fold-landscape-detail-regular-zh.png](pane-width-r8k-before-fold-landscape-detail-regular-zh.png) | 184,647 | before | `fold-landscape` (932x704) | 1.0 | zh | 324.19 | 851.0 / 2447 | 34.78% | — |
| 26 | [pane-width-r8k-before-fold-landscape-pnl-zh.png](pane-width-r8k-before-fold-landscape-pnl-zh.png) | 177,357 | before | `fold-landscape` (932x704) | 1.0 | zh | 324.19 | 851.0 / 2447 | 34.78% | — |
| 27 | [pane-width-r8k-before-fold-landscape-positions-zh.png](pane-width-r8k-before-fold-landscape-positions-zh.png) | 113,815 | before | `fold-landscape` (932x704) | 1.0 | zh | 324.19 | 851.0 / 2447 | 34.78% | — |
| 28 | [pane-width-r8k-before-fold-landscape-detail-regular-en.png](pane-width-r8k-before-fold-landscape-detail-regular-en.png) | 188,794 | before | `fold-landscape` (932x704) | 1.0 | en | 324.19 | 851.0 / 2447 | 34.78% | — |
| 29 | [pane-width-r8k-before-fold-landscape-pnl-en.png](pane-width-r8k-before-fold-landscape-pnl-en.png) | 182,103 | before | `fold-landscape` (932x704) | 1.0 | en | 324.19 | 851.0 / 2447 | 34.78% | — |
| 30 | [pane-width-r8k-before-fold-landscape-positions-en.png](pane-width-r8k-before-fold-landscape-positions-en.png) | 121,063 | before | `fold-landscape` (932x704) | 1.0 | en | 324.19 | 851.0 / 2447 | 34.78% | — |
| 31 | [pane-width-r8k-before-fold-landscape-detail-ah-zh.png](pane-width-r8k-before-fold-landscape-detail-ah-zh.png) | 192,887 | before | `fold-landscape` (932x704) | 1.0 | zh | 324.19 | 851.0 / 2447 | 34.78% | — |
| 32 | [pane-width-r8k-before-fold-landscape-detail-ah-en.png](pane-width-r8k-before-fold-landscape-detail-ah-en.png) | 202,273 | before | `fold-landscape` (932x704) | 1.0 | en | 324.19 | 851.0 / 2447 | 34.78% | — |
| 33 | [pane-width-r8k-after-portrait-detail-regular-zh.png](pane-width-r8k-after-portrait-detail-regular-zh.png) | 166,608 | after | `portrait` (840x1100) | 1.0 | zh | 256.00 | 672.0 / 2205 | 30.48% | 28.2 |
| 34 | [pane-width-r8k-after-portrait-pnl-zh.png](pane-width-r8k-after-portrait-pnl-zh.png) | 132,208 | after | `portrait` (840x1100) | 1.0 | zh | 256.00 | 672.0 / 2205 | 30.48% | 28.2 |
| 35 | [pane-width-r8k-after-portrait-positions-zh.png](pane-width-r8k-after-portrait-positions-zh.png) | 84,959 | after | `portrait` (840x1100) | 1.0 | zh | 256.00 | 672.0 / 2205 | 30.48% | 28.2 |
| 36 | [pane-width-r8k-after-portrait-detail-regular-en.png](pane-width-r8k-after-portrait-detail-regular-en.png) | 171,248 | after | `portrait` (840x1100) | 1.0 | en | 264.00 | 693.0 / 2205 | 31.43% | 33.1 |
| 37 | [pane-width-r8k-after-portrait-pnl-en.png](pane-width-r8k-after-portrait-pnl-en.png) | 132,811 | after | `portrait` (840x1100) | 1.0 | en | 264.00 | 693.0 / 2205 | 31.43% | 33.1 |
| 38 | [pane-width-r8k-after-portrait-positions-en.png](pane-width-r8k-after-portrait-positions-en.png) | 90,020 | after | `portrait` (840x1100) | 1.0 | en | 264.00 | 693.0 / 2205 | 31.43% | 33.1 |
| 39 | [pane-width-r8k-after-portrait-detail-ah-zh.png](pane-width-r8k-after-portrait-detail-ah-zh.png) | 180,650 | after | `portrait` (840x1100) | 1.0 | zh | 256.00 | 672.0 / 2205 | 30.48% | 28.2 |
| 40 | [pane-width-r8k-after-portrait-detail-ah-en.png](pane-width-r8k-after-portrait-detail-ah-en.png) | 187,754 | after | `portrait` (840x1100) | 1.0 | en | 264.00 | 693.0 / 2205 | 31.43% | 33.1 |
| 41 | [pane-width-r8k-after-landscape-detail-regular-zh.png](pane-width-r8k-after-landscape-detail-regular-zh.png) | 149,510 | after | `landscape` (1100x840) | 1.0 | zh | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 42 | [pane-width-r8k-after-landscape-pnl-zh.png](pane-width-r8k-after-landscape-pnl-zh.png) | 146,417 | after | `landscape` (1100x840) | 1.0 | zh | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 43 | [pane-width-r8k-after-landscape-positions-zh.png](pane-width-r8k-after-landscape-positions-zh.png) | 90,137 | after | `landscape` (1100x840) | 1.0 | zh | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 44 | [pane-width-r8k-after-landscape-detail-regular-en.png](pane-width-r8k-after-landscape-detail-regular-en.png) | 150,688 | after | `landscape` (1100x840) | 1.0 | en | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 45 | [pane-width-r8k-after-landscape-pnl-en.png](pane-width-r8k-after-landscape-pnl-en.png) | 149,366 | after | `landscape` (1100x840) | 1.0 | en | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 46 | [pane-width-r8k-after-landscape-positions-en.png](pane-width-r8k-after-landscape-positions-en.png) | 94,260 | after | `landscape` (1100x840) | 1.0 | en | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 47 | [pane-width-r8k-after-landscape-detail-ah-zh.png](pane-width-r8k-after-landscape-detail-ah-zh.png) | 161,412 | after | `landscape` (1100x840) | 1.0 | zh | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 48 | [pane-width-r8k-after-landscape-detail-ah-en.png](pane-width-r8k-after-landscape-detail-ah-en.png) | 167,805 | after | `landscape` (1100x840) | 1.0 | en | 300.19 | 788.0 / 2888 | 27.29% | 60.2 |
| 49 | [pane-width-r8k-after-fold-portrait-detail-regular-zh.png](pane-width-r8k-after-fold-portrait-detail-regular-zh.png) | 189,438 | after | `fold-portrait` (704x932) | 1.0 | zh | 256.00 | 672.0 / 1848 | 36.36% | 28.2 |
| 50 | [pane-width-r8k-after-fold-portrait-pnl-zh.png](pane-width-r8k-after-fold-portrait-pnl-zh.png) | 162,261 | after | `fold-portrait` (704x932) | 1.0 | zh | 256.00 | 672.0 / 1848 | 36.36% | 28.2 |
| 51 | [pane-width-r8k-after-fold-portrait-positions-zh.png](pane-width-r8k-after-fold-portrait-positions-zh.png) | 107,430 | after | `fold-portrait` (704x932) | 1.0 | zh | 256.00 | 672.0 / 1848 | 36.36% | 28.2 |
| 52 | [pane-width-r8k-after-fold-portrait-detail-regular-en.png](pane-width-r8k-after-fold-portrait-detail-regular-en.png) | 196,525 | after | `fold-portrait` (704x932) | 1.0 | en | 264.00 | 693.0 / 1848 | 37.50% | 33.1 |
| 53 | [pane-width-r8k-after-fold-portrait-pnl-en.png](pane-width-r8k-after-fold-portrait-pnl-en.png) | 166,773 | after | `fold-portrait` (704x932) | 1.0 | en | 264.00 | 693.0 / 1848 | 37.50% | 33.1 |
| 54 | [pane-width-r8k-after-fold-portrait-positions-en.png](pane-width-r8k-after-fold-portrait-positions-en.png) | 113,457 | after | `fold-portrait` (704x932) | 1.0 | en | 264.00 | 693.0 / 1848 | 37.50% | 33.1 |
| 55 | [pane-width-r8k-after-fold-portrait-detail-ah-zh.png](pane-width-r8k-after-fold-portrait-detail-ah-zh.png) | 202,693 | after | `fold-portrait` (704x932) | 1.0 | zh | 256.00 | 672.0 / 1848 | 36.36% | 28.2 |
| 56 | [pane-width-r8k-after-fold-portrait-detail-ah-en.png](pane-width-r8k-after-fold-portrait-detail-ah-en.png) | 212,374 | after | `fold-portrait` (704x932) | 1.0 | en | 264.00 | 693.0 / 1848 | 37.50% | 33.1 |
| 57 | [pane-width-r8k-after-fold-landscape-detail-regular-zh.png](pane-width-r8k-after-fold-landscape-detail-regular-zh.png) | 182,833 | after | `fold-landscape` (932x704) | 1.0 | zh | 280.00 | 735.0 / 2447 | 30.04% | 52.2 |
| 58 | [pane-width-r8k-after-fold-landscape-pnl-zh.png](pane-width-r8k-after-fold-landscape-pnl-zh.png) | 179,036 | after | `fold-landscape` (932x704) | 1.0 | zh | 280.00 | 735.0 / 2447 | 30.04% | 52.2 |
| 59 | [pane-width-r8k-after-fold-landscape-positions-zh.png](pane-width-r8k-after-fold-landscape-positions-zh.png) | 111,682 | after | `fold-landscape` (932x704) | 1.0 | zh | 280.00 | 735.0 / 2447 | 30.04% | 52.2 |
| 60 | [pane-width-r8k-after-fold-landscape-detail-regular-en.png](pane-width-r8k-after-fold-landscape-detail-regular-en.png) | 186,743 | after | `fold-landscape` (932x704) | 1.0 | en | 280.00 | 735.0 / 2447 | 30.04% | 49.1 |
| 61 | [pane-width-r8k-after-fold-landscape-pnl-en.png](pane-width-r8k-after-fold-landscape-pnl-en.png) | 183,509 | after | `fold-landscape` (932x704) | 1.0 | en | 280.00 | 735.0 / 2447 | 30.04% | 49.1 |
| 62 | [pane-width-r8k-after-fold-landscape-positions-en.png](pane-width-r8k-after-fold-landscape-positions-en.png) | 117,893 | after | `fold-landscape` (932x704) | 1.0 | en | 280.00 | 735.0 / 2447 | 30.04% | 49.1 |
| 63 | [pane-width-r8k-after-fold-landscape-detail-ah-zh.png](pane-width-r8k-after-fold-landscape-detail-ah-zh.png) | 191,730 | after | `fold-landscape` (932x704) | 1.0 | zh | 280.00 | 735.0 / 2447 | 30.04% | 52.2 |
| 64 | [pane-width-r8k-after-fold-landscape-detail-ah-en.png](pane-width-r8k-after-fold-landscape-detail-ah-en.png) | 200,697 | after | `fold-landscape` (932x704) | 1.0 | en | 280.00 | 735.0 / 2447 | 30.04% | 49.1 |
| 65 | [pane-width-r8k-after-portrait-detail-ah-fs130-zh.png](pane-width-r8k-after-portrait-detail-ah-fs130-zh.png) | 205,190 | after | `portrait` (840x1100) | 1.3 | zh | 320.00 | 840.0 / 2205 | 38.10% | 57.1 |
| 66 | [pane-width-r8k-after-portrait-detail-ah-fs130-en.png](pane-width-r8k-after-portrait-detail-ah-fs130-en.png) | 217,761 | after | `portrait` (840x1100) | 1.3 | en | 328.00 | 861.0 / 2205 | 39.05% | 60.2 |
| 67 | [pane-width-r8k-after-landscape-detail-ah-fs130-zh.png](pane-width-r8k-after-landscape-detail-ah-fs130-zh.png) | 194,910 | after | `landscape` (1100x840) | 1.3 | zh | 320.00 | 840.0 / 2888 | 29.09% | 57.1 |
| 68 | [pane-width-r8k-after-landscape-detail-ah-fs130-en.png](pane-width-r8k-after-landscape-detail-ah-fs130-en.png) | 207,990 | after | `landscape` (1100x840) | 1.3 | en | 328.00 | 861.0 / 2888 | 29.81% | 60.2 |
| 69 | [pane-width-r8k-after-cover-list-zh.png](pane-width-r8k-after-cover-list-zh.png) | 127,762 | after | `cover` (345x840) | 1.0 | zh | 345.14 | 906.0 / 906 | 100.00% | 60.2 |
| 70 | [pane-width-r8k-after-cover-list-en.png](pane-width-r8k-after-cover-list-en.png) | 134,276 | after | `cover` (345x840) | 1.0 | en | 345.14 | 906.0 / 906 | 100.00% | 60.2 |

## Side-by-Side Comparison Images (in notes directory)

| File | Bytes | Left (Before) | Right (After) |
|---|---:|---|---|
| [pane-width-r8k-compare-portrait-zh.png](pane-width-r8k-compare-portrait-zh.png) | 265,306 | 324.19 dp (38.59%) | 256.00 dp (30.48%) |
| [pane-width-r8k-compare-portrait-en.png](pane-width-r8k-compare-portrait-en.png) | 268,809 | 324.19 dp (38.59%) | 264.00 dp (31.43%) |
| [pane-width-r8k-compare-landscape-zh.png](pane-width-r8k-compare-landscape-zh.png) | 250,523 | 360.00 dp (32.72%) | 300.19 dp (27.29%) |
| [pane-width-r8k-compare-landscape-en.png](pane-width-r8k-compare-landscape-en.png) | 251,921 | 360.00 dp (32.72%) | 300.19 dp (27.29%) |
