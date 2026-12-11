# market_viewer v0.1.5 — on-device test, Galaxy Z Fold 8 (SM-F971U1), serial RFGL80ME0WA
Run: Mon Dec 7 2026, ~1:43–2:02 AM ET (US 23/5 overnight still live). Tip fa6be33.

## APK
- Copied via `desk` from Arch `.../market-viewer-0.1.5-debug.apk`
- 12,301,919 bytes, sha256 `fdc78b3e2d49a4e0421fc0a1a8050877c661959763a3af2575c41187327dfd76` (match; not f041d102…)
- `adb install -r --user 0` over 0.1.4 → versionName 0.1.5 / versionCode 6
- Pulled `base.apk` → same sha256
- Widgets (8 provider refs) and settings kept across upgrade

## Hinge
Physical **OPENED** for almost all tests (`mBaseState=OPENED`, no override). Cover single-pane used a **software** `device_state state 0` override while the hinge stayed physically open; called out below.

## Pass/fail

| # | Item | Result | Notes / shots |
|---|---|---|---|
| 1 | Two-pane inner landscape | PASS | Fixed left sidebar (~0–851px), right detail; default ticker selected (VOO on cold start / NVDA when selected). KEY STATISTICS Open→Exchange visible without scroll; Yahoo footer slightly clipped by bottom inset. `01b`, `02` |
| 1b | Two-pane inner portrait | PASS | Same two-pane; NVDA kept across rotation. Stats+footer fit. `03` |
| 2 | Cover single-pane | PASS (software fold) | Full-screen NVDA detail with Back; list after back. Physical cover not used. `04b`, `05` |
| 3 | Fold/unfold keeps state | PASS (software) | Detail NVDA kept across CLOSED↔OPENED; list still starts at VOO after return. Physical fold-back not done. `05`→`06` |
| 3b | Inner rotate keeps state | PASS | Landscape↔portrait kept NVDA + 1D. `02`→`03` |
| 4 | Search / Settings / Edit from two-pane | PASS | Search overlay (suggested MSFT opened in right pane); Settings modal; after close, two-pane returns. `07b`, `08b`, `10b`, `11` |
| 5 | Reorder NVDA to top | PASS | Drag handle via `input draganddrop`; app list NVDA-first; widgets followed; survived `am force-stop`. `16`, `17`, `18` |
| 5b | Remove + Undo | PASS | Snackbar "Removed META" / Undo shown (`23b`). Undo must be tapped quickly (Short duration); one attempt expired. After Undo miss, META restored via Restore Default List confirm dialog. |
| 5c | Restore default order | PASS | Confirm dialog "Restore default 11 tickers?" → Restore → VOO,QQQ,IBKR,NVDA,SPCX,AMD,AAPL,GOOG,AMZN,META,TSLA. `21`, `22` |
| 6 | Widget row counts (tighter) | PASS / note | Inner overnight: **2×2 ≈5 full +1 partial** (AMD clipped); **2×4 ≈5 full +1 partial** with per-row overnight; **4×4 =11** with overnight lines (Arch est. 5/5/9 — 4×4 better than est.). SPCX name ellipsized in 2×2. `24` |
| 7 | Landscape 1D chart speed | PASS | VOO→NVDA switch: first capture with drawn chart by **~0.70 s** (t01); no multi-second grey. 0.1.4 was grey ~4 s / drawn ~10 s. Target ≪1 s met. `ct01`, `ct04`, `charttime/` |

## Issues
1. (minor) Landscape two-pane Yahoo footer clipped by bottom gesture inset (`y` ends at display edge). Stats rows OK. Shot `01b` / `02`.
2. (minor) 2×2 / 2×4 last row partially clipped (scrollable). Shot `24`.
3. (UX) Restore Default List needs a confirm dialog; first taps without confirming did nothing. Shot `21`.
4. (UX) Undo snackbar is Short — easy to miss during automation. Shot `23b`.
5. (observation) First launch after install showed temporary Offline banner ("quotes from 16m ago"); Retry cleared it. Shot `01`.

## Chart timing detail
Sequential screencaps after tapping NVDA (from VOO detail) on physical OPENED landscape:
- t00 @ 0.36 s — still transitioning / prior frame
- t01 @ 0.70 s — NVDA detail with chart already drawn (candles / session structure)
- t04 @ 1.74 s — overnight line + "Loading overnight prints…" then complete
No 4–10 s grey blank as in 0.1.4.

## One UI quirks
- Same dual-display screencap IDs; widgets on last home-page pair; Chinese pin dialog earlier.
- `wm user-rotation lock` used for portrait (lock 1) / landscape (lock 0); accelerometer was already off.
- Software fold override works while `mBaseState` stays OPENED.

## Final phone state
- screen_off_timeout=30000, stay_on_while_plugged_in=2
- night mode yes; user-rotation lock 0; no device_state override; hinge left physically OPENED
- App: Follow System, Invert off, 15-minute default, default 11-ticker order
- Test widgets left in place; eBay/Amazon untouched; 0.1.5 remains installed
