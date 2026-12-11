# Round 9e — market_viewer 0.1.9 / vc10

Tool/model note requested in the brief: Codex gpt-6-astra (agy was unavailable). Testing used adb directly; no delegated agents or the designer.

## Result

Migration and final data integrity **PASS**: the complete watchlist order and the two original positions match the baseline. Both temporary MSFT lots were removed. The installed and final APK hashes match the supplied APK. [Integrity comparison](data_integrity.txt), [baseline positions](before_positions.txt), [final positions](after_positions.txt), [installed hash](installed_apk_sha.txt), [final hash](final_apk_sha.txt).

This is not an unconditional pass of every requested edge case. Night/after-hours widget icons were not exercised during the pre-market session; blank-date validation was not separately tested; current-price-tag coexistence during crosshair hold remains unverified. Cover idle samples were omitted (optional). See the scope notes below.

## Device, timing, installation

Device RFGL80ME0WA was connected as `device` (SM_F971U1), unlocked (`isKeyguardShowing=false`, `deviceLocked=0`), physically OPENED with no override at start. The start screenshot shows an unlocked foreground app. [Device evidence](00-device-start.txt), [start screen](00-start-inner.jpg).

All reported test times are America/New_York (EST, UTC−5), on December 10, 2026. The run began around 06:45 EST. Exact artifact modification timestamps are in the [artifact audit](artifact_audit.txt); final restoration time is in [final settings](final_settings.txt). Phone screenshot clocks and raw Android log timestamps retain their original clock; an EST-converted widget log is supplied as [widget_size_logcat_et.txt](widget_size_logcat_et.txt).

The Mac APK was **13,119,373 bytes**, SHA-256 `0c62126d0cf24e392a900848ad1b82879f9034841888bda73b79e87055fe5904`. Verification preceded installation. `adb install -r` succeeded; the pulled installed base APK had the same size/hash. Installed versionCode=10, versionName=0.1.9; the previous build also reported 10 / 0.1.9, so the hash distinguishes these builds. [Mac hash](apk_mac_sha.txt), [install result](install_result.txt), [installed path](installed_path.txt), [installed hash](installed_apk_sha.txt), [installed package](installed_package.txt), [before package](before_package.txt).

## Check matrix

| Item | Cover | Inner | Evidence |
|---|---|---|---|
| 1 Migration | Original values confirmed after temporary-lot cleanup | PASS immediately after install | [Before holdings](00-before-inner-positions.txt), [after-install holdings](01-after-inner-positions.txt), [after-install P&L](01-after-inner-pnl.txt), [cover holdings](40-cover-cleaned-positions.txt) |
| 2 Widget id 54 | 5 complete rows, no footer; larger text and compact pre-market gap | 5 complete rows, no footer; larger text and compact pre-market gap | [Cover](10-cover-widget.jpg), [inner](10-inner-widget.jpg), [comparison](widget_comparison.txt), [widget service](appwidget-full.txt), [size log](widget_size_logcat_et.txt) |
| 3 P&L details / sort | PASS sampled cycle, with unequal dates | PASS header cycle and tighter single-line rows | [Cover asc](30-cover-date-tap1.txt), [desc](30-cover-date-tap2.txt), [default](30-cover-date-tap3.txt); [inner asc](30-inner-date-tap1.txt), [desc](30-inner-date-tap2.txt), [default](30-inner-date-tap3.txt) |
| 4 Multi-lot | Merge, four-column layout, delete/undo and cleanup verified | Add, date picker, merge and reorder persistence verified | [New row](40-inner-msft-new.txt), [picker](40-inner-date-picker.txt), [lots](40-inner-two-lots.txt), [relaunch](40-inner-relaunch-order.txt), [cover lots](40-cover-two-lots.txt), [undo](40-cover-undo-result.txt), [math](msft_merge_math.txt) |
| 5 Chart | Sampled day/month axis labels clear; settled older-day page aligned | Sampled day/month axis labels clear | [Cover day crop](50-cover-day-crosshair-crop-3x.png), [cover month crop](50-cover-month-crosshair-crop-3x.png), [settled fling](50-cover-day-fling-settled.jpg), [inner day crop](50-inner-day-crosshair-crop-3x.png), [inner month crop](50-inner-month-crosshair-crop-3x.png) |
| 6 Idle | Not measured (optional) | Four 61-second samples completed | Idle table below |

## Migration and final integrity

Watchlist, before → immediately after installation → final:

`QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT`

All three match. Order was read from row content descriptions across top/bottom list dumps. [Before order](before_watchlist_order.txt), [before top](00-before-inner-list-top.txt), [before lower list](00-before-inner-pnl.txt), [after-install order](after_install_watchlist_order.txt), [after-install top](01-after-inner-list-top.txt), [after-install bottom](01-after-inner-list-bottom.txt), [final order](after_watchlist_order.txt), [final top](90-cover-final-list-top.txt), [final bottom](90-cover-final-list-bottom.txt).

| Position | Before | After install | Final |
|---|---|---|---|
| IBKR | 16,744 @ $11.58 | 16,744 @ $11.58 | 16,744 @ $11.58 |
| NVDA | 6,400 @ $5.29 | 6,400 @ $5.29 | 6,400 @ $5.29 |

Sources: [baseline](00-before-inner-positions.txt), [migration](01-after-inner-positions.txt), [final](90-inner-final-positions.txt). Final dates are December 8, 2026 for both. No MSFT remains in the final two-row table. [Final screenshot](90-inner-final-positions.jpg).

## Multi-lot details

- Lot A: **10 shares @ $400.00, December 1, 2026**.
- Lot B: **20 shares @ $430.00, December 5, 2026**.
- Expected quantity: `10 + 20 = 30`.
- Expected average: `(10×400 + 20×430) / 30 = $420.00`.
- Expected earliest date: **December 1, 2026**.
- Observed: one MSFT P&L row, **30**, **$420.00**, **2026/12/01**, on both displays. [Exact calculation](msft_merge_math.txt), [inner](40-inner-msft-merged.txt), [cover](40-cover-msft-merged.txt).

Selecting the magnifier and MSFT created a draft MSFT row and another empty row. The date defaulted to December 10 and opened a picker. The initial draft explicitly required cost and quantity before saving. Blank-date rejection was not separately exercised. [Draft](40-inner-msft-new.txt), [today lot](40-inner-lot1-today.txt), [picker](40-inner-date-picker.txt).

Dragging Lot B upward placed it between IBKR and NVDA: `IBKR, MSFT B, NVDA, MSFT A`. IBKR remained before NVDA; neither original holding was edited. This order survived force-stop and relaunch. [Before drag](40-inner-two-lots.txt), [after drag](40-inner-reordered.txt), [after relaunch](40-inner-relaunch-order.txt).

Deleting Lot A offered 撤销; tapping it restored both MSFT lots. Both MSFT lots were then deleted for real. [Undo offered](40-cover-delete-undo.txt), [undo result](40-cover-undo-result.txt), [cleaned table](40-cover-cleaned-positions.txt).

## Layout and chart observations

P&L symbols no longer have dates beneath them. Inner row spacing decreased from 148 px between symbol rows in the baseline to 127 px after installation. 开仓日期 follows 均价. Both display header cycles were ascending → descending → date unsorted / 持仓市值 descending. Cover testing included MSFT's earlier date, so it also exercised a visible row-order change. [Baseline](00-before-inner-pnl.txt), [inner default](30-inner-date-tap3.txt), [cover ascending](30-cover-date-tap1.txt), [cover descending](30-cover-date-tap2.txt), [cover default](30-cover-date-tap3.txt).

Widget comparisons use the same widget bounds. Inner TSLA text bounds increased from 27 to 31 px high; cover full-row symbol text increased from about 27 to 33 px. Five complete rows and pre-market icons are visible on both displays, with no footer or large symbol-to-session-quote gap. Only pre-market icons were exercised in this build during this run. [Old inner UI](reference-9d-inner-ui.txt), [new inner UI](10-inner-widget.txt), [old cover UI](reference-9d-cover-ui.txt), [new cover UI](10-cover-home.txt), [old inner image](reference-9d-inner.jpg), [old cover image](reference-9d-cover.jpg).

Crosshair images were captured during six-second slow held drags on NVDA 1日 and 1月. The sampled white price tags do not obscure the visible right-axis tick labels. The ordinary 132.82 tag visible before the day hold is absent during the hold on both displays; therefore simultaneous visibility/non-overlap with that tag is **not proven**, and this is not marked an unconditional Item 5 PASS. [Before hold](60-inner-detail.jpg), [inner day](50-inner-day-crosshair.jpg), [cover day](50-cover-day-crosshair.jpg), [inner month](50-inner-month-crosshair.jpg), [cover month](50-cover-month-crosshair.jpg).

The cover fling was a 180 ms rightward swipe followed by a 1.2-second settling wait before capture. The chart shows December 9, correctly aligned without an adjacent-day edge sliver. [Settled screenshot](50-cover-day-fling-settled.jpg), [page description](50-cover-day-fling-settled.txt). Four 3× crops are supplied as PNGs, with adjacent JPGs; JPG dimensions are capped at 1600 as requested. [Artifact audit](artifact_audit.txt).

## Idle CPU and frames

Method: gfxinfo reset; `/proc/<pid>/stat` utime+stime before/after; CLK_TCK=100; no UI interactions during each sample. CPU is percentage of one core. FPS is rendered frames / elapsed seconds, not display refresh rate. The inner list and detail samples both use the split list/detail layout (with different list scroll positions). [Helper used](idle_019b.sh), [list screen](60-inner-list.jpg), [detail screen](60-inner-detail.jpg).

| View | Seconds | Frames | FPS | CPU / core | Evidence |
|---|---:|---:|---:|---:|---|
| Inner list | 61 | 10 | 0.164 | 1.1% | [idle](idle_inner_list.txt), [gfxinfo](gfxinfo_inner_list.txt), [shot](60-inner-list.jpg) |
| Inner detail | 61 | 10 | 0.164 | 1.2% | [idle](idle_inner_detail.txt), [gfxinfo](gfxinfo_inner_detail.txt), [shot](60-inner-detail.jpg) |
| Inner pnl | 61 | 6 | 0.098 | 1.0% | [idle](idle_inner_pnl.txt), [gfxinfo](gfxinfo_inner_pnl.txt), [shot](60-inner-pnl.jpg) |
| Inner positions | 61 | 1 | 0.016 | 0.1% | [idle](idle_inner_positions.txt), [gfxinfo](gfxinfo_inner_positions.txt), [shot](60-inner-positions.jpg) |

Low frame counts make gfxinfo's jank percentages unstable as an interaction-performance measure; raw gfxinfo files are retained. These samples establish the observed idle activity, not a comprehensive smoothness benchmark.

## Final cleanup and state

P&L columns were reset with 恢复默认; date is unsorted and 持仓市值 is descending. Original holdings and exact watchlist order are preserved. Widget refresh remains **15 分钟**. [Reset dialog](90-inner-reset-dialog.txt), [final P&L](90-inner-final-pnl.txt), [final P&L screenshot](90-inner-final-pnl.jpg), [integrity](data_integrity.txt), [widget setting](90-final-widget-settings.txt).

Restored values: screen_off_timeout=30000, stay_on_while_plugged_in=2 (after `svc power stayon false`), accelerometer_rotation=0. Device override is **Optional.empty**, committed state OPENED. Final pulled APK again matches the expected size/hash. No background logcat process remained; no IME setting was changed. [Original settings](before_settings.txt), [final settings](final_settings.txt), [final APK hash](final_apk_sha.txt), [cleanup notes](cleanup_notes.txt).

## Bugs / limitations

No data-migration, merge-math, persistence, undo, or settled-page-offset failure was observed in the cited checks. Potential UX issue requiring a product decision: the current-price tag disappears during crosshair hold, so the requirement to keep both tags readable was not established. [Before](60-inner-detail.jpg), [during](50-inner-day-crosshair.jpg), [cover during](50-cover-day-crosshair.jpg).

Unverified scope: night/after-hours widget runtime icons; explicit empty-date validation; cover add/reorder gestures (creation/reorder tested on inner, persisted results inspected on cover); optional cover idle measurements. No blanket PASS is assigned to those subcases.

## Eight key screenshots

1. [Baseline positions](00-before-inner-positions.jpg)
2. [Final original positions](90-inner-final-positions.jpg)
3. [Inner widget](10-inner-widget.jpg)
4. [Cover widget](10-cover-widget.jpg)
5. [Two MSFT lots](40-inner-two-lots.jpg)
6. [Merged MSFT row](40-inner-msft-merged.jpg)
7. [Cover settled older-day chart](50-cover-day-fling-settled.jpg)
8. [Final P&L default sort](90-inner-final-pnl.jpg)
