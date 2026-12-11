# Codex brief: market_viewer 0.1.9 (vc10, multi-lot) device retest, Round 9e (Galaxy Z Fold 8)

You drive adb yourself. adb = `/opt/homebrew/bin/adb -s RFGL80ME0WA`. Helpers in ~/dev/market_viewer_verify_work/: `a.sh` (adb wrapper), `ui.sh` (uiautomator dump; prints "[bounds] 'text' 'desc'"), `shot.sh` and `idle_019b.sh` (both write to the OLD 0.1.9b folder — copy them into the new shots folder and change D= to /Users/zyin/dev/market_viewer_verify_0.1.9d_shots/ before use).
Shots/logs folder (create it): /Users/zyin/dev/market_viewer_verify_0.1.9d_shots/
Inner display id 4630947004648141459 (2448x1848), cover display id 4630947123231501204. `screencap -d <id>`. `pm list packages` needs `--user 0`. Package: info.zhuoyin.marketviewer.
Report all times in America/New_York (phone clock is UTC+8, 13 h ahead; use `TZ=America/New_York date`).
File naming: prefix with item number and screen, e.g. `00-before-inner-pnl.jpg`, `10-cover-widget.jpg`, `40-inner-msft-merged.jpg`. Always save a JPG (`sips -s format jpeg -s formatOptions 70 -Z 1600`) next to each PNG, and save UI dump text next to key shots.

## STEP 0: device present + unlocked (FIRST)
- `adb devices -l`. If RFGL80ME0WA is not listed as `device`, stop and write CODEX_REPORT.md saying "no device".
- Keyguard: `dumpsys window | grep -iE 'mDreamingLockscreen|isStatusBarKeyguard|KeyguardShowing|showing='`, `dumpsys trust | grep -iE 'trusted|deviceLocked'`, plus a screencap of the active display. If the PIN pad / keyguard / lock screen is showing, STOP. NEVER enter or bypass the PIN. Write CODEX_REPORT.md saying "locked" with evidence, and finish.
- Record original settings BEFORE changing anything (before_settings.txt): `settings get system screen_off_timeout`, `settings get global stay_on_while_plugged_in`, `settings get system accelerometer_rotation`, `dumpsys device_state | grep -E 'mCommittedState|mOverrideState'`.
- Keep screen awake: `svc power stayon true`.

## STEP 1: baseline BEFORE install (required)
APK on Mac: /Users/zyin/dev/market_viewer_verify_work/market-viewer-0.1.9d-vc10-debug.apk
Expected: 13,119,373 bytes, SHA-256 0c62126d0cf24e392a900848ad1b82879f9034841888bda73b79e87055fe5904, versionCode 10, versionName 0.1.9.
- Verify size + sha256 on Mac first (apk_mac_sha.txt). If it differs, STOP and report.
- Record currently installed versionCode/versionName.
- BEFORE install, capture Zhuo's baseline:
  - Launch the app. Screenshot + UI dump of the main list (watchlist order via content-desc; scroll to get all tickers).
  - 更多 → 盈亏: screenshot + UI dump of the P&L page (00-before-*-pnl.*).
  - 更多 → 编辑持仓: screenshot + UI dump of the positions page (00-before-*-positions.*). Read only; back out without saving.
  - Expected watchlist: QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT.
  - Expected positions: IBKR 16744 @ $11.58, NVDA 6400 @ $5.29.
  - Save before_watchlist_order.txt and before_positions.txt.

## STEP 2: install
- `adb install -r <apk>`. Then `pm path info.zhuoyin.marketviewer`, pull base.apk as installed-base.apk, confirm size + sha256 (installed_apk_sha.txt). Confirm versionCode=10.
- Immediately re-check watchlist and positions against the baseline (migration check — Item 1). Save after_install_watchlist_order.txt and after_install_positions.txt + shots.

## HARD RULES
- NEVER enter the phone PIN. If keyguard appears at any time, stop, restore settings, report "locked".
- No repo changes, no git push/publish. Don't contact anyone. Never use Claude Code.
- Zhuo's REAL data: watchlist order must stay exactly QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT. Positions IBKR 16744 sh (avg $11.58) and NVDA 6400 sh (avg $5.29) must NOT be edited or removed. Do not remove/reorder any watchlist ticker. Do not sign out; no real credentials.
- The ONLY throwaway data is MSFT lots you add for Item 4. Delete ONLY those MSFT lots at the end. Prefer not to touch IBKR/NVDA rows at all.
- Don't touch the home-screen eBay/Amazon folder. Don't add, remove, or resize home-screen widgets.
- Widget refresh interval: record it (should be 15 分钟). Don't change it permanently.
- P&L table: you may sort/edit columns for testing, but at the end reset with 恢复默认 and clear sort (3rd tap on a header should return to default 持仓市值 descending — verify this in Item 3).
- Text input: keyboard may be in Pinyin; if `input text` produces Chinese, switch to English (US) via long-press spacebar. Don't change system IME permanently.
- Cover vs inner: record physical state. For the other screen use `cmd device_state state 3` (OPENED/inner) / `cmd device_state state 0` (CLOSED/cover). Verify with screencap which display is active. Always `cmd device_state state reset` at the end.

## CHECKS (both cover and inner where applicable)

### Item 1: data migration (MOST IMPORTANT)
- After install, positions must be exactly IBKR 16744 @ $11.58 and NVDA 6400 @ $5.29.
- Watchlist order unchanged. Screenshot P&L and 编辑持仓; compare to baseline. Do NOT edit those two positions.

### Item 2: 2x2 widget (id 54)
- Home screen page with "股市 2×2" (widget id 54). Screenshot.
- Font should be bigger than the previous build (round 9d shots in ~/dev/market_viewer_verify_0.1.9c_shots/10-*-widget-*.jpg for comparison — copy a couple into this folder as reference-9d-*.jpg for side-by-side).
- No big gap between the symbol and the night-session price.
- Inner: 5 full rows. Cover: 4–5 rows. Still no footer. Night/pre-market/after-hours icons still present.
- Capture `adb logcat -d -s MVWidgetSize:D` to widget_size_logcat.txt.
- `dumpsys appwidget | grep -iE 'marketviewer|appWidgetId'` (read only).

### Item 3: P&L position details
- 盈亏 → 持仓明细: no date under the symbol; each row is one line; rows are tighter than before.
- There is a 开仓日期 column after 均价.
- Tapping 开仓日期 header sorts by date (asc then desc).
- A 3rd tap on the same header returns to the default sort (持仓市值 descending). Confirm with UI dumps and screenshots.

### Item 4: Edit-positions table (multi-lot)
Go to 更多 → 编辑持仓. The table now has four columns: 代码 / 成本价 / 数量 / 持仓日期.
- a) The last row's symbol cell is a magnifier. Tap it, search/pick MSFT. That row becomes a real lot and a new empty row appears below. Screenshot.
- b) 持仓日期 is required, defaults to today, opens a date picker when tapped. Screenshot the picker.
- c) Add a FIRST MSFT lot: pick a quantity, cost price, and date (e.g. 10 shares @ $400 on a past date, or similar — record exact values).
- d) Add a SECOND MSFT lot with a DIFFERENT quantity, price, and date.
- e) On the P&L page, MSFT should merge into ONE row: shares summed, average cost weighted by shares, 开仓日期 = earliest lot date. Record the exact math in msft_merge_math.txt (show lot1, lot2, expected sum/avg/earliest, and what the UI shows). Screenshot.
- f) Drag handle on each row reorders rows. Only reorder MSFT rows if you can; NEVER leave IBKR/NVDA out of their original relative order. If you must move them for a test, move them back and verify. Force-stop (`am force-stop info.zhuoyin.marketviewer`), relaunch, confirm MSFT row order survived.
- g) Delete button removes a row and offers undo — try undo once on an MSFT row, then delete for real.
- h) At the END, delete ONLY the MSFT lots. Confirm positions are back to IBKR + NVDA only.

### Item 5: chart crosshair
- NVDA 1日 chart: hold and drag the crosshair. The crosshair price tag must NOT cover any right-axis tick or the current-price tag. Screenshot during hold. Create 3x zoomed crops of the right-axis area (use `sips` or python/Pillow) and save as 50-*-crosshair-crop-3x.png/.jpg.
- Also test 1月 candlestick chart the same way, with a 3x crop.
- On the cover screen: after a swipe page (horizontal fling to an older day), wait for the animation to settle (~1 s), then screenshot. The chart must not keep a horizontal offset / edge sliver of the neighbouring day.

### Item 6: idle CPU and frames
Same method as round 9c/9d: gfxinfo reset + /proc/<pid>/stat utime+stime ticks, ~60 s untouched foreground windows.
Measure on the inner screen (and cover if time permits):
(1) main list, (2) NVDA detail, (3) P&L 盈亏, (4) 编辑持仓 positions page.
Save idle_<screen>_<view>.txt, gfxinfo_*.txt, one screenshot each. Report frames, fps, CPU % of one core.

## FINAL CLEANUP (always)
- Delete only MSFT lots. Confirm positions = IBKR 16744 @ $11.58, NVDA 6400 @ $5.29.
- Reset P&L table: 恢复默认, and clear sort to default 持仓市值 descending (use 3rd-tap behavior if needed). Screenshot.
- Record final watchlist order and positions with shots (after_watchlist_order.txt, after_positions.txt). Compare to baseline — must match exactly.
- Widget refresh still 15 分钟.
- Restore: `settings put system screen_off_timeout 30000`, `svc power stayon false`, then `settings put global stay_on_while_plugged_in 2`, `settings put system accelerometer_rotation 0`, `cmd device_state state reset`. Read back into final_settings.txt; confirm mOverrideState=Optional.empty.
- Pull base.apk again; confirm sha256 (final_apk_sha.txt).
- Kill any background logcat.

## REPORT
Write /Users/zyin/dev/market_viewer_verify_0.1.9d_shots/CODEX_REPORT.md containing:
- tool/model note: you are Codex gpt-6-astra (agy was unavailable)
- device state at start, install verification (size, sha256, versionCode)
- table: Item | Cover | Inner | evidence
- Item 1 migration before/after comparison
- Item 4 MSFT merge math (lots, expected, observed)
- idle table
- data integrity baseline vs final
- final state (settings, P&L reset, APK hash)
- bugs found
- 6–8 best screenshots
Be factual; every claim must cite a file. Do not claim PASS without evidence.
