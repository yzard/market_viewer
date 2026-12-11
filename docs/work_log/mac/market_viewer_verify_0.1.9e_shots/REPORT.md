# market_viewer 0.1.9 (tip 1467bcd) — Round 9f on-device test (run 3, 19:38–19:57 ET, 2026-12-10)

Device: Z Fold 8, adb RFGL80ME0WA. Driven by **Codex CLI gpt-6-astra** (agy binary still absent on the Mac). This bot ran no adb/UI steps. All times ET. (Phone clock is 13 h ahead, shows 12月11日.)
Earlier attempts (00-/01- files): stopped without installing (other apps in foreground). Run 3 files use the 02- prefix. Full Codex report: CODEX_REPORT_RUN3.md.

## OVERALL: FAIL on data integrity — the agent accidentally deleted Zhuo's AMD lot (700 @ 36.38, 2026-12-08). It was NOT restored (permission needed).
At 19:50:40 ET, on the cover screen, an intended blank-area tap at (1790,240) landed on AMD's 删除 (trash) button, which the on-screen keyboard had shifted into that spot (bounds [1700,169][1826,295]). AMD's lot disappeared. Evidence: 02-incident.txt, 02-refresh-cover-positions-observation1.jpg/.txt (pre-tap UI with the delete control), 02-input_checks.txt, 02-data_integrity.txt. This is an agent input error, not an app bug. (App gives no confirmation on trash tap, which is a UX risk but not tested here.)
The watchlist is unchanged (AMD is still on it). Only the lot is missing.

## Hash checks
| File | Bytes | SHA-256 |
|---|---|---|
| Mac market-viewer-0.1.9f-debug.apk | 13,123,962 | 6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8 (matches) |
| Phone base.apk after `adb install -r` (19:41 ET) | 13,123,962 | 6e5b5805…70d8 (matches), versionCode 10 / 0.1.9 |
| Phone base.apk at end (19:56 ET) | 13,123,962 | same, matches |
Files: 02-apk_mac_sha.txt, 02-installed_apk_sha.txt, 02-final_apk_sha.txt.

## Baseline (before install, 02-before-inner-positions.*, 02-before_positions.txt) vs final (02-cleanup-inner-positions.*)
Dates all 2026/12/08.
| # | Symbol | Cost | Qty | Final |
|---|---|---|---|---|
| 1 | IBKR | 12.89 | 18360 | identical |
| 2 | NVDA | 5.29 | 6400 | identical |
| 3 | AAPL | 113.57 | 700 | identical |
| 4 | META | 215.15 | 50 | identical |
| 5 | AMZN | 49.76 | 200 | identical |
| 6 | **AMD** | 36.38 | 700 | **MISSING (deleted by agent error)** |
| 7 | SPY | 253.20 | 250 | values identical, now row 6 |
Watchlist before = after: QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD, GOOG, AAPL, AMZN, META, VOO, ANT (02-before_watchlist_order.txt, 02-after_watchlist_order.txt). Immediately after install all 7 lots + the watchlist matched the baseline (02-postinstall-comparison.txt).
(Note: this baseline is bigger than the earlier "IBKR 18360, NVDA 6400, AMD 700" — Zhuo's list also has AAPL 700, META 50, AMZN 200, SPY 250, and IBKR cost 12.89.)

## Items
| Item | Cover | Inner | Status | Reason / evidence |
|---|---|---|---|---|
| 1 New lot dated before a later split | TSLA row reopened: exact | saved, reopened, P&L and stock detail checked | **PASS** | Throwaway TSLA lot entered 7 shares @ $123.45, 持仓日期 2022-01-03 (before the 3-for-1 split of Aug 2022). After saving and reopening, 编辑持仓 shows 123.45 / 7 / 22/01/03 unchanged; the stock detail shows 7股 · 均价 $123.45, 成本 $864.15 · 2022年1月3日 购入. Not converted to post-split numbers. 02-split-inner-reopened, 02-split-inner-detail, 02-split-inner-pnl, 02-split-cover-reopened(-bottom), 02-split_lot_entered.txt. (The first "entered" shot was an unsaved draft; saved only after focus moved.) |
| 1b Saved lot auto-adjusted by a later split/reverse split | – | – | **NOT TESTABLE** | Needs a real future split event; can't be simulated safely on the device and data sources must not be changed. |
| 2 Refresh jump: 编辑持仓 | draft kept up to the incident; scroll check invalidated by the AMD deletion | draft "29" and page/row bounds kept over 19:44–19:46 captures | **PARTIAL** | No jump to list/detail (topResumedActivity stayed MainActivity); typed draft kept. But the captured quotes didn't prove multiple refreshes while on this page, and the cover run was cut short by the incident. 02-refresh-observations.txt, 02-input_checks.txt. |
| 2 Refresh jump: 盈亏 | prices changed across 19:52:18 → 19:52:57 → 19:53:37; order and row bounds kept | update time 19:47:03 → 19:47:33 → 19:48:19; order kept; blank taps caused no navigation | **PASS (inner) / PARTIAL (cover)** | Cover ran after the AMD loss, with 7 rows, and its header time was off-screen. 02-refresh-inner-pnl-*, 02-refresh-cover-pnl-*, 02-refresh-observations.txt. |
| 3 P&L sort | asc/desc/default seen, but on 7 rows (AMD already missing) | asc → desc → default 持仓市值 降序 on all 8 lots | **PASS (inner) / PARTIAL (cover)** | Inner: price asc 19:48:31 (IBKR 76.82, NVDA 125.02, AMZN 249.25, AAPL 340.95, TSLA 346.07, AMD 405.30, META 641.03, SPY 702.57), desc 19:48:38, 3rd tap 19:48:42 back to value-descending (IBKR 1,410,415 > NVDA 799,938 > AMD 283,710 > AAPL 238,665 > SPY 175,642 > AMZN 49,850 > META 32,052 > TSLA 2,422). Values moved between refreshes (NVDA 125.02 → 124.99), and the sorts used the newest ones. A refresh didn't reorder rows. A full ticker-by-ticker cross-check against the list quotes at the same instant wasn't done. 02-sort-observations.txt, 02-sort-inner-tap1/2/3. |

## Cleanup
- Throwaway TSLA lot deleted (via a fresh UI lookup of its own 删除 TSLA row); draft cleared; no watchlist entry added.
- P&L sort left at the default 持仓市值 descending (02-final-inner-pnl-default).
- Widget refresh interval: 15 分钟 (02-final-widget-settings).
- Settings readback (02-final_settings.txt): screen_off_timeout 30000, stay_on_while_plugged_in 2, accelerometer_rotation 0, mOverrideState Optional.empty. Cover tests used `device_state state 0`, a simulated fold with the base staying OPENED.
- No other-app foreground changes occurred in this run. Zhuo didn't take over the phone. No screenshots of other apps were saved.

## Action needed
Restore Zhuo's AMD lot: 700 shares @ $36.38, 持仓日期 2026-12-08, placed between AMZN and SPY. Codex asked for permission and I haven't done it, because the rules say not to edit his lots without his say-so. Needs Zhuo's OK, then a device agent to re-add it exactly and re-run the integrity capture.
