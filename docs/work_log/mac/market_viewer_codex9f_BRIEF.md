# Codex brief: market_viewer 0.1.9 (tip 1467bcd) device test, Round 9f (Galaxy Z Fold 8)

You drive adb yourself. adb = `/opt/homebrew/bin/adb -s RFGL80ME0WA`. Helpers in ~/dev/market_viewer_verify_work/: `a.sh` (adb wrapper), `ui.sh` (uiautomator dump; prints "[bounds] 'text' 'desc'"), `shot.sh` (writes to the OLD 0.1.9b folder; copy it and change D= to /Users/zyin/dev/market_viewer_verify_0.1.9e_shots/ before use).
Shots/logs folder (create it): /Users/zyin/dev/market_viewer_verify_0.1.9e_shots/
Inner display id 4630947004648141459 (2448x1848), cover display id 4630947123231501204. `screencap -d <id>`. `pm list packages` needs `--user 0`. Package: info.zhuoyin.marketviewer.
Report all times in America/New_York (phone clock is UTC+8, 13 h ahead; use `TZ=America/New_York date`).
File naming: prefix with item number and screen, e.g. `00-before-inner-pnl.jpg`, `10-inner-split-lot.jpg`, `20-cover-refresh.jpg`, `30-inner-sort-tap2.jpg`. Always save a JPG (`sips -s format jpeg -s formatOptions 70 -Z 1600`) next to each PNG, and save a UI dump text next to key shots.

## STEP 0: device present + unlocked (FIRST)
- `adb devices -l` (save 00-adb-devices.txt). If RFGL80ME0WA is not listed as `device`, stop and write CODEX_REPORT.md saying "no device".
- Keyguard: `dumpsys window | grep -iE 'mDreamingLockscreen|isStatusBarKeyguard|KeyguardShowing|showing='`, `dumpsys trust | grep -iE 'trusted|deviceLocked'`, plus a screencap of the active display. If the PIN pad / keyguard / lock screen is showing, STOP. NEVER enter or bypass the PIN. Write CODEX_REPORT.md saying "locked" with evidence, and finish.
- Record original settings BEFORE changing anything (before_settings.txt): `settings get system screen_off_timeout`, `settings get global stay_on_while_plugged_in`, `settings get system accelerometer_rotation`, `dumpsys device_state | grep -E 'mCommittedState|mOverrideState'`.
- Keep screen awake: `svc power stayon true`.

## STEP 1: baseline BEFORE install (required)
APK on Mac: /Users/zyin/dev/market_viewer_verify_work/market-viewer-0.1.9f-debug.apk (tip 1467bcd)
Expected: 13,123,962 bytes, SHA-256 6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8, versionCode 10, versionName 0.1.9.
- Verify size + sha256 on Mac first (apk_mac_sha.txt). If it differs, STOP and report.
- Record currently installed version (before_package.txt).
- BEFORE install, capture Zhuo's baseline (screenshots + UI dumps):
  - main list / watchlist order (scroll to get all tickers; content-desc "TICKER, name, price, %")
  - 更多 → 盈亏 (P&L page)
  - 更多 → 编辑持仓 (positions page; the 4-column multi-lot table 代码 / 成本价 / 数量 / 持仓日期). Read only; back out without changing anything.
  - Expected watchlist: QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT.
  - Expected positions: IBKR 16744 @ $11.58, NVDA 6400 @ $5.29 (持仓日期 2026/12/08).
  - Save before_watchlist_order.txt and before_positions.txt.

## STEP 2: install
- `adb install -r <apk>` (keeps data). Then `pm path info.zhuoyin.marketviewer`, pull base.apk as installed-base.apk, confirm size + sha256 (installed_apk_sha.txt).
- Re-check watchlist and positions right after install vs baseline.

## HARD RULES
- NEVER enter the phone PIN. If keyguard appears at any time, stop, restore settings, report "locked".
- No repo changes, no data-source changes, no git push/publish. Don't contact anyone. Never use Claude Code.
- Zhuo's REAL data: watchlist order must stay exactly QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT. Positions IBKR 16744 @ $11.58 and NVDA 6400 @ $5.29 (2026/12/08) must NOT be edited, deleted or reordered. Do not sign out; no real credentials.
- Throwaway lots only. For the split test use a symbol that split after the date you enter, e.g. TSLA (3-for-1 Aug 2022) or AMZN (20-for-1 June 2022), or NFLX (10-for-1 Nov 2025), AVGO (10-for-1 July 2024). Avoid adding a new NVDA lot, because Zhuo has a real NVDA lot and you must never delete his. Never edit or delete Zhuo's IBKR/NVDA rows. Delete ONLY your throwaway lots at the end.
- Don't touch the home-screen eBay/Amazon folder. Don't add, remove, or resize home-screen widgets.
- Widget refresh interval: record it (should be 15 分钟). Don't change it.
- Text input: keyboard may be in Pinyin; if `input text` produces Chinese, switch to English (US) via long-press spacebar. Don't change system IME permanently.
- Cover vs inner: record physical state. For the other screen use `cmd device_state state 3` (inner) / `cmd device_state state 0` (cover). Verify with screencap which display is active. Always `cmd device_state state reset` at the end.
- The run starts around 10:00 ET (US regular session). Note which session is live.

## TEST ITEMS (cover and inner where stated)

### Item 1: splits
Goal: a newly added lot with 持仓日期 BEFORE a known past split must keep the quantity and cost price exactly as entered (not converted by the later split).
- In 更多 → 编辑持仓, add a throwaway lot for a symbol that had a split after the date you enter. Options: TSLA (3-for-1 Aug 2022, 5-for-1 Aug 2020), AMZN (20-for-1 June 2022), GOOG/GOOGL (20-for-1 July 2022), AVGO (10-for-1 July 2024), NVDA (10-for-1 June 2024 — but do NOT touch Zhuo's real NVDA lot; if you add a separate NVDA lot, make sure at cleanup you delete only your own lot, e.g. by distinct date). Prefer TSLA or AMZN.
- Set 持仓日期 to a date before that split (e.g. 2022-01-03 for TSLA, or 2024-01-03 for NVDA). Enter a distinctive quantity and cost (e.g. 7 shares @ $123.45) and record the exact values (split_lot_entered.txt).
- Save (changes autosave). Back out, reopen 编辑持仓, and confirm the row still shows exactly the entered quantity and cost price, and the date. Also check the P&L page for that symbol (quantity/均价 should reflect the entered values, not split-adjusted).
- Screenshots + UI dumps: 10-*-split-lot-entered, 10-*-split-lot-reopened, 10-*-split-lot-pnl.
- The claim "an already-saved lot gets adjusted automatically by a later split/reverse-split": this requires a split to happen AFTER the lot was saved, which cannot be simulated on-device without changing data sources. Unless the app has a safe debug option (do not modify data sources), mark this NOT TESTABLE and explain why.
- Do this on the inner screen; also take one cover screenshot of the reopened lot.

### Item 2: refresh jump
On BOTH cover and inner, for (a) 编辑持仓 (edit-positions) page and (b) 盈亏 (P&L) page:
- Stay on the page across several price refreshes. Watch the footer/header update time ("更新于", "更新中…") or logcat quote updates to confirm refreshes happened; record the times (ET). Aim for at least 2–3 refreshes (e.g. observe for 2–4 minutes on each page; the app updates live while open).
- Tap blank areas a few times.
- If possible, start typing in an editable field on edit-positions (e.g. a draft empty row's 数量 field — but do NOT save a stray lot; clear it afterwards) to check content being typed is kept.
- Confirm: no jump back to the stock list or a stock detail page; scroll position kept; typed content kept. Before/after screenshots and `dumpsys activity activities | grep topResumedActivity`.
- Files: 20-<screen>-<page>-before/after.jpg + .txt.

### Item 3: P&L sort
- On 盈亏, record the 持仓明细 row order and values (持仓市值, 价格 etc.). Wait through a price refresh (record old vs new values / timestamps). Confirm the row order did NOT change due to the refresh.
- Tap a column header to sort ascending, tap again descending, tap a 3rd time back to default (持仓市值 descending). Each sort should use the latest values: show the values displayed for the rows at each tap, and compare to the latest quotes shown elsewhere (e.g. the list pane) at the same moment.
- Do on inner and cover.
- Files: 30-<screen>-sort-before-refresh, -after-refresh, -tap1, -tap2, -tap3.

## FINAL CLEANUP (always)
- Delete ONLY your throwaway lots. Confirm positions = IBKR 16744 @ $11.58 (2026/12/08), NVDA 6400 @ $5.29 (2026/12/08) only.
- Clear any draft/typed content you left in the empty row.
- P&L table: default sort 持仓市值 descending (use 3rd-tap behavior if needed); 恢复默认 if columns changed.
- Record final watchlist order and positions (after_watchlist_order.txt, after_positions.txt) with shots. Compare to baseline — must match exactly (data_integrity.txt).
- Widget refresh still 15 分钟.
- Restore: `settings put system screen_off_timeout 30000`, `svc power stayon false`, then `settings put global stay_on_while_plugged_in 2`, `settings put system accelerometer_rotation 0`, `cmd device_state state reset`. Read back into final_settings.txt; confirm mOverrideState=Optional.empty.
- Pull base.apk again; confirm sha256 (final_apk_sha.txt).

## REPORT
Write /Users/zyin/dev/market_viewer_verify_0.1.9e_shots/CODEX_REPORT.md containing:
- tool/model note: Codex gpt-6-astra (agy CLI unavailable)
- device state at start, install verification (size, sha256, versionCode)
- table: Item | Cover | Inner | PASS/PARTIAL/FAIL/NOT TESTABLE | reason | evidence
- Item 1 split details (symbol, split, entered vs observed quantity/cost/date)
- Item 2 refresh observations (refresh times, pages stayed, scroll/typed content)
- Item 3 sort sequence and values
- baseline vs final data
- final state (settings, P&L sort, APK hash)
- bugs found
- 4–8 best screenshots
Be factual; every claim must cite a file. Do not claim PASS without evidence.
