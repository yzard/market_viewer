# Codex brief: market_viewer 0.1.9 (vc10) device retest, Round 9d (Galaxy Z Fold 8)

You drive adb yourself. adb = `/opt/homebrew/bin/adb -s RFGL80ME0WA`. Helpers in ~/dev/market_viewer_verify_work/: `a.sh` (adb wrapper), `ui.sh` (uiautomator dump, prints "[bounds] 'text' 'desc'"), `shot.sh` and `idle_019b.sh` (NOTE: both write to the OLD 0.1.9b folder; copy them into the new shots folder and change their D= to /Users/zyin/dev/market_viewer_verify_0.1.9c_shots/ before use).
Shots/logs folder (create it): /Users/zyin/dev/market_viewer_verify_0.1.9c_shots/
Inner display id 4630947004648141459 (2448x1848), cover display id 4630947123231501204. `screencap -d <id>`. `pm list packages` needs `--user 0`. Package: info.zhuoyin.marketviewer.
Report all times in America/New_York (the phone clock is UTC+8, 13 h ahead; use `TZ=America/New_York date`).
File naming: prefix with the item number and the screen, e.g. `10-cover-widget.jpg`, `10-inner-widget.jpg`, `20-inner-chart-swipe-right-1.jpg`, `50-cover-pnl.jpg`. Always save a JPG (sips -s format jpeg -s formatOptions 70 -Z 1600) next to each PNG, and save the UI dump text next to key shots.

## STEP 0: device present + unlocked (do this FIRST)
- `adb devices -l`. If RFGL80ME0WA is not listed as `device`, stop and write CODEX_REPORT.md saying "no device".
- Keyguard: `dumpsys window | grep -iE 'mDreamingLockscreen|isStatusBarKeyguard|KeyguardShowing|showing='`, `dumpsys trust | grep -iE 'trusted|deviceLocked'`, plus a screencap of the active display. If the PIN pad / keyguard / lock screen is showing, STOP. NEVER enter or bypass the PIN. Do not install, do not change anything. Write CODEX_REPORT.md saying "locked" with the evidence files, and finish.
- Record original screen/system settings BEFORE changing anything (save before_settings.txt): `settings get system screen_off_timeout`, `settings get global stay_on_while_plugged_in`, `settings get system accelerometer_rotation`, `dumpsys device_state | grep -E 'mCommittedState|mOverrideState'`.
- Keep screen awake during testing: `svc power stayon true`.

## STEP 1: install the new build (only if unlocked)
APK on the Mac: /Users/zyin/dev/market_viewer_verify_work/market-viewer-0.1.9c-vc10-debug.apk
Expected: 12,958,112 bytes, SHA-256 0bb3170a11b2ecbc2109c05479471526d6dbd2433566ef731b4d68fe41af732d, versionCode 10, versionName 0.1.9.
- Verify size + sha256 on the Mac first (save apk_mac_sha.txt). If it differs, STOP and report.
- Record currently installed versionCode/versionName (`dumpsys package info.zhuoyin.marketviewer | grep -E 'versionCode|versionName'`).
- BEFORE install, record Zhuo's data: launch the app, read the full watchlist order via content-desc (scroll; e.g. "TICKER, name, price, %") and the positions from 更多 → 编辑持仓 (read only; back out without saving). Save before_watchlist_order.txt and before_positions.txt + shots 00-before-*.
  Expected watchlist: QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT. Expected positions: IBKR 16744 @ $11.58, NVDA 6400 @ $5.29.
- `adb install -r <apk>`. Then `pm path info.zhuoyin.marketviewer`, pull base.apk to the shots folder as installed-base.apk, and confirm size + sha256 match (installed_apk_sha.txt). Confirm versionCode=10.
- `adb install -r` keeps app data; confirm the watchlist/positions survived (compare with before).

## HARD RULES
- NEVER enter the phone PIN. If the keyguard/PIN pad appears at any time, stop device work, restore settings, and report "locked".
- No repo changes, no git push/publish. Don't contact anyone. Never use Claude Code.
- Zhuo's REAL data: watchlist order must stay exactly QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT. Positions IBKR 16744 sh (avg $11.58) and NVDA 6400 sh (avg $5.29) must NOT be edited or removed. Do not remove/reorder any watchlist ticker. Do not sign out of anything; no real credentials.
- Avoid adding positions. If a temporary position is truly needed, add only a throwaway AAPL position and remove only that one at the end. Prefer not to add any.
- Don't touch the home-screen eBay/Amazon folder. Don't add, remove, or resize home-screen widgets.
- Widget refresh interval: read it in 更多 → 设置 and record it (it should be 15 分钟). Don't change it permanently; if you change it, restore it.
- P&L table settings are only view settings: you may show/hide/reorder/resize/sort columns for testing, but at the end reset with 恢复默认 and clear any sort.
- Text input: the keyboard may be in Pinyin; if `input text` produces Chinese, switch it to English (US) via long-press spacebar. Don't change system IME settings permanently.
- Cover vs inner: the phone may be physically closed (cover active) or open (inner active). Record the physical state. For the other screen, you may use a simulated fold: `cmd device_state state 3` (OPENED -> inner) / `cmd device_state state 0` (CLOSED -> cover). Verify with a screencap of each display id which is active (the inactive display is usually black/off). Always `cmd device_state state reset` at the end. If simulation does not switch the active display, say so and report which screen(s) were tested.

## CHECKS (do each on BOTH cover and inner where applicable; state which screen each result is for)

### Item 1: existing 2x2 widget (id 54)
- On the home screen page containing the market widget "股市 2×2" (widget id 54), take a screenshot. Count the ticker rows visible. Expected: at most 5 rows.
- Check whether the widget's list can be scrolled to more tickers: do a slow vertical swipe inside the widget bounds (and check for a scrollbar in the screenshot). Screenshot before/after. Note: a swipe on the home screen may instead turn pages; be careful not to long-press (that opens edit mode) and do not touch the eBay/Amazon folder. If the swipe turns the home page, report that and use the evidence you have.
- Capture `adb logcat -d -s MVWidgetSize:D` to widget_size_logcat.txt (it logs real launcher sizes). If empty, also try `logcat -d | grep -i MVWidgetSize`. If still empty, you may trigger a widget redraw by going to the home screen / toggling screen state (no widget changes), then re-dump.
- Also list widgets: `dumpsys appwidget | grep -iE 'marketviewer|appWidgetId'` (read only).

### Item 2: NVDA 1D detail chart day paging by fling
- Open NVDA detail, select 1D range. Note the page indicator (e.g. 1/6) and the date shown.
- Horizontal FLING (quick swipe) on the chart: swipe RIGHT (finger moves left->right) should go to OLDER trading days; swipe LEFT should go back toward today. Use `input swipe x1 y1 x2 y2 <short duration ~100-200ms>` inside the chart area. Screenshot after each fling and record page indicator/date.
- Hold-and-drag: `input swipe x1 y1 x2 y2 1500` (slow) or `input motionevent DOWN/MOVE/UP` with pauses, to scrub the crosshair. The crosshair should move and show a value; the page must NOT change. Take a screenshot DURING the hold if possible (e.g. screencap right after MOVE events, before UP) and after release.
- The bottom ‹ › pager should still work too.

### Item 3: News
- News should appear in TWO places, collapsed by default: (a) at the bottom of the detail screen (scroll the detail pane to the bottom), and (b) as 财经新闻 in the ⋯ (更多) menu.
- Screenshot the collapsed states. Expand each. Tap one article: it should open in the default browser, no crash. Check `logcat -d | grep -iE 'FATAL|AndroidRuntime'` for the package. Then BACK to the app and confirm the app is in front (`dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'`).
- If news is absent, say "news not present" with evidence.

### Item 4: exact alarms
- `appops get info.zhuoyin.marketviewer SCHEDULE_EXACT_ALARM` (save appops_exact.txt). Also `dumpsys package info.zhuoyin.marketviewer | grep -i exact`.
- `dumpsys alarm | grep -n -A10 marketviewer` (save alarm_dump_*.txt): record alarm type, window length, origWhen/whenElapsed/maxWhenElapsed, and convert to ET. Look at the alarm history / batch sections for deliveries of info.zhuoyin.marketviewer.
- Determine the NEXT widget refresh lateness at the current 15-minute interval: start a background filtered logcat (`adb logcat -v threadtime > logcat_alarm_run.txt &`) early in the session, and note scheduled vs actual fire times for marketviewer alarms and widget update lines (updateAppWidgetView / AppWidget / id 54). If one delivery can be captured while you do other items, use it; otherwise wait for one delivery near the end (up to ~20 min). Don't change the interval. Report whether the alarm is exact or windowed, window length, and observed lateness.

### Item 5: P&L 持仓明细 table (更多 → 盈亏)
Check and screenshot each:
- a) 11 columns; 代码 column is gray, locked, and frozen during horizontal scroll (scroll the table horizontally and confirm 代码 stays in place).
- b) The 编辑 sheet: show/hide a column, and reorder columns with ↑/↓. Back out and confirm the table reflects it. (Later 恢复默认.)
- c) Long-press a column header and drag it to reorder. Long-press a column divider and drag to resize the column.
- d) Tap a header to sort ascending, tap again for descending (note the sort arrow/indicator).
- e) Persistence: after changing column visibility/order (and a sort), force-stop the app (`am force-stop info.zhuoyin.marketviewer`), relaunch, go to 盈亏, and check whether the column settings and sort persisted.
- f) Large numbers shrink to fit (e.g. IBKR 16744 shares × price = large market value; check no clipping/ellipsis), and there is NO 排序 button in the top right.
- g) Labels read YTD盈亏 / YTD% and 开仓盈亏 / 开仓%.
- Read-only for positions: do not edit IBKR/NVDA.
- After ALL item 5 tests (and after the item 6 P&L idle measurement), reset the table: 恢复默认 (in the 编辑 sheet) and clear the sort (tap the sorted header until unsorted, or whatever the UI offers). Screenshot the default table.

### Item 6: idle CPU and frames (60 s windows, same method as round 9c: idle helper = gfxinfo reset + /proc/<pid>/stat utime+stime ticks)
Measure on the inner screen (and on the cover too if time permits, at least for list and P&L), with the app in the foreground and untouched:
(1) main list, (2) NVDA detail, (3) NVDA detail with News expanded, (4) P&L 盈亏 page.
For each: save idle_<screen>_<view>.txt, gfxinfo_<screen>_<view>.txt and one screenshot. Report frames, fps, CPU % of one core.
Round 9c reference (two-pane): list 10 frames/61 s = 0.16 fps, CPU 1.1%; detail 0.18 fps, 1.3%; P&L 0.15 fps, 1.4%.

## FINAL CLEANUP (always, even if something failed)
- P&L table reset to defaults (恢复默认) and sort cleared; screenshot.
- If a throwaway AAPL position was added, remove only it.
- Record final watchlist order (after_watchlist_order.txt) and positions (after_positions.txt) with shots.
- Record widget refresh interval in settings (should still be 15 分钟).
- Restore: `settings put system screen_off_timeout 30000`, `svc power stayon false`, then `settings put global stay_on_while_plugged_in 2`, `settings put system accelerometer_rotation 0`, `cmd device_state state reset`. Read them back into final_settings.txt and confirm mOverrideState=Optional.empty.
- Pull base.apk again and confirm sha256 (final_apk_sha.txt).
- Kill any background logcat you started.

## REPORT
Write /Users/zyin/dev/market_viewer_verify_0.1.9c_shots/CODEX_REPORT.md containing:
- device state at start (connected? locked?), install verification (size, sha256, versionCode before/after)
- a table: Item | Cover result (PASS/FAIL/PARTIAL/NOT TESTED) | Inner result | evidence files
- exact-alarm findings (granted? exact vs windowed, window length, scheduled vs delivered ET, lateness)
- idle table (screen, view, seconds, frames, fps, CPU %)
- data integrity before/after (watchlist order, positions)
- final state (settings readback, device_state override, P&L reset, APK hash)
- bugs found
- list of files created, and the 4–8 best screenshots that show the key results.
Be factual; every claim must cite a file in the folder. Do not claim PASS without evidence.
