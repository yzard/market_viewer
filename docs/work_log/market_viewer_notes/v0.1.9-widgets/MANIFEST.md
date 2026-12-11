# Market Viewer 0.1.9 widget captures

Android rendered the widget views with a replayed watchlist on the Pixel 6 API 35 Docker emulator. The time zone was America/New_York. The Fold cover and inner captures use simulated widget dimensions.

## Overnight comparisons

The nine baseline PNGs come from the 0.1.9 release at `8144017`. Both builds use the same Sunday, December 6, 10:48 PM fixture. IBKR has a regular quote and no overnight print.

| Widget | Window | Size (dp) | Before, English dark | After, English dark | After, Chinese light |
|---|---|---|---|---|---|
| 2×2 | Reference | 168 × 162 | [Before](before-2x2-reference-overnight-en-dark.png) | [After](after-2x2-reference-overnight-en-dark.png) | [After](after-2x2-reference-overnight-zh-light.png) |
| 2×4 | Reference | 336 × 162 | [Before](before-2x4-reference-overnight-en-dark.png) | [After](after-2x4-reference-overnight-en-dark.png) | [After](after-2x4-reference-overnight-zh-light.png) |
| 4×4 | Reference | 336 × 346 | [Before](before-4x4-reference-overnight-en-dark.png) | [After](after-4x4-reference-overnight-en-dark.png) | [After](after-4x4-reference-overnight-zh-light.png) |
| 2×2 | Cover | 132 × 140 | [Before](before-2x2-cover-overnight-en-dark.png) | [After](after-2x2-cover-overnight-en-dark.png) | [After](after-2x2-cover-overnight-zh-light.png) |
| 2×4 | Cover | 268 × 140 | [Before](before-2x4-cover-overnight-en-dark.png) | [After](after-2x4-cover-overnight-en-dark.png) | [After](after-2x4-cover-overnight-zh-light.png) |
| 4×4 | Cover | 268 × 292 | [Before](before-4x4-cover-overnight-en-dark.png) | [After](after-4x4-cover-overnight-en-dark.png) | [After](after-4x4-cover-overnight-zh-light.png) |
| 2×2 | Inner | 196 × 156 | [Before](before-2x2-inner-overnight-en-dark.png) | [After](after-2x2-inner-overnight-en-dark.png) | [After](after-2x2-inner-overnight-zh-light.png) |
| 2×4 | Inner | 396 × 156 | [Before](before-2x4-inner-overnight-en-dark.png) | [After](after-2x4-inner-overnight-en-dark.png) | [After](after-2x4-inner-overnight-zh-light.png) |
| 4×4 | Inner | 396 × 320 | [Before](before-4x4-inner-overnight-en-dark.png) | [After](after-4x4-inner-overnight-en-dark.png) | [After](after-4x4-inner-overnight-zh-light.png) |

## Pre-market and post-market

The reference captures use Monday, December 7, at 8 AM and 5 PM Eastern. IBKR has no current session print in either fixture.

| Widget | Pre-market, English dark | Post-market, Chinese light |
|---|---|---|
| 2×2 | [Pre-market](after-2x2-reference-pre-en-dark.png) | [Post-market](after-2x2-reference-post-zh-light.png) |
| 2×4 | [Pre-market](after-2x4-reference-pre-en-dark.png) | [Post-market](after-2x4-reference-post-zh-light.png) |
| 4×4 | [Pre-market](after-4x4-reference-pre-en-dark.png) | [Post-market](after-4x4-reference-post-zh-light.png) |

## 2×2 layout on the overnight watchlist

Font sizes below use the emulator's default text scale. The three gaps run from symbol to session price, session price to chart, and chart to regular price.

| Window | Symbol | Session price | Regular price | Change | Gaps (dp) | Sparkline (dp) |
|---|---:|---:|---:|---:|---|---|
| Reference, 168 dp | 12 | 9.5 | 12 | 9 | 2 / 3 / 3 | 28 × 16 |
| Cover, 132 dp | 9 | 8 | 9.5 | 7.5 | 2 / 2 / 2 | 21 × 14 |
| Inner, 196 dp | 14 | 10.5 | 13 | 10 | 4 / 6 / 6 | 28 × 16 |

All three windows show the full session price beside the symbol. The cover chart measures 55 pixels at 2.625 pixels per dp. A separate device test exercises the under-chart fallback at 110 dp with a session price of 12345.89.

The renderer measures the widest session quote and regular price block once per watchlist update. The session text ends at the same edge on every row. IBKR keeps an empty session cell. Each 4×4 capture shows company names on the second line.

## Build and test results

The after images use implementation commit `28deef0`, version 0.1.9, code 10. All 78 unit tests and 35 connected tests passed. The separate idle and Chinese system locale tests also passed. List, Detail and P&L each rendered zero frames during an eight-second idle sample. Lint reported zero errors and 73 warnings.
