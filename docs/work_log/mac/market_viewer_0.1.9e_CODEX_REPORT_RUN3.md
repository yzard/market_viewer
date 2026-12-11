# Round 9f — RUN 3

**Overall: FAIL — agent-caused loss of the original AMD lot. AMD has not been restored; permission is pending.** At **2026-12-10 19:50:40.640838 ET**, an intended blank-area tap at `(1790,240)` hit AMD’s delete control, whose keyboard-shifted bounds were `[1700,169][1826,295]`. This violated the brief. The later viewport shift was caused by deletion, not established as a refresh defect. I recognized the missing AMD while reviewing cover sort captures, stopped feature testing, disclosed the error, and requested permission to restore the exact baseline. See [incident](02-incident.txt), [pre-tap UI](02-refresh-cover-positions-observation1.txt), [input log](02-input_checks.txt), and [confirmation](02-incident-cover-positions.txt).

Tool/model: Codex gpt-6-astra; adb and local Python helpers; no agy. Times below are America/New_York, **December 10, 2026** (December 11 on the phone). This was the after-hours session, not the regular session described in the older brief. [Preflight](02-preflight.txt), [baseline P&L](02-before-inner-pnl.txt).

## Preflight and installation

Device RFGL80ME0WA was connected, awake, and unlocked (`deviceLocked=0`, keyguard false). Initial foreground was Samsung Launcher. The one authorized initial launch opened Market Viewer. Foreground/power checks preceded UI inputs; Market Viewer-owned popup windows were resolved by window ownership. Some captures were refused during popup dismissal transitions and retried after read-only verification. No other-app screenshots were saved. The installer temporarily showed SystemUI `PackageUpdateActivity`, then automatically returned to Market Viewer without another launch. [Preflight](02-preflight.txt), [launch](02-start.txt), [checks](02-input_checks.txt), [post-install focus](02-postinstall-focus.txt).

Original settings: timeout 30000, plugged-in stay-awake 2, rotation 0; physical/base state OPENED, no override. Keep-awake was enabled for testing. Cover was tested with state 0 while the physical base remained OPENED; this is a simulated closed-state test, not a physical fold. Screenshots used the specified cover display ID. [Original settings](02-before_settings.txt), [cover state](02-cover-state.txt), [stable display state](02-cover-display-stable.txt).

| APK | Bytes | SHA-256 | Evidence |
|---|---:|---|---|
| Mac input | 13,123,962 | `6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8` | [Mac hash](02-apk_mac_sha.txt) |
| Installed base.apk | 13,123,962 | same | [Installed hash](02-installed_apk_sha.txt) |
| Final base.apk | 13,123,962 | same | [Final hash](02-final_apk_sha.txt) |

`adb install -r` succeeded. Installed versionCode 10, versionName 0.1.9. All seven original lots and all 13 watchlist symbols matched immediately after installation. [Install](02-install.txt), [installed version/hash](02-installed_apk_sha.txt), [post-install comparison](02-postinstall-comparison.txt), [positions](02-postinstall-inner-positions.txt).

## Test results

| Item | Cover | Inner | Status | Reason | Evidence |
|---|---|---|---|---|---|
| 1: newly entered pre-split lot | Reopened values exact | Saved/reopened, P&L and detail checked | PASS (narrow feature check) | TSLA remained 7 @ 123.45, dated 2022-01-03 | [Cover](02-split-cover-reopened-bottom.txt), [inner reopen](02-split-inner-reopened.txt), [detail](02-split-inner-detail.txt), [P&L](02-split-inner-pnl.txt) |
| 1: future split/reverse split on saved lot | Not simulated | Not simulated | NOT TESTABLE | Requires future real event; no data-source changes or safe simulation used | [Test record](02-split_lot_entered.txt) |
| 2: positions refresh, scroll, typing | Draft retained; accidental AMD deletion invalidates test | Draft/page/row bounds retained; multiple refreshes unproven | FAIL for run; inner PARTIAL | Agent input error on cover; no reliable quote-refresh evidence on positions | [Incident](02-incident.txt), [observations](02-refresh-observations.txt) |
| 2: P&L refresh | Two price changes; visible rows/bounds retained | Two update-time advances; no navigation jump | PARTIAL overall | Narrow observations positive, but cover used altered holdings; inner table fit without meaningful scroll displacement | [Observations](02-refresh-observations.txt), [inner before](02-refresh-inner-pnl-before.txt), [inner after](02-refresh-inner-pnl-refresh2.txt), [cover before](02-refresh-cover-pnl-before.txt), [cover after](02-refresh-cover-pnl-refresh2.txt) |
| 3: sorting | Asc/desc/default sequence observed on seven holdings after AMD loss | Asc/desc/default observed on all eight lots including TSLA | PARTIAL overall | Correct displayed-value ordering; cover dataset compromised and independent quote comparison incomplete | [Sort values](02-sort-observations.txt), [cover quote reference](02-cover-quotes-sort-reference.txt) |
| Data integrity | AMD absent | Six original lots remain | FAIL | Original AMD deleted by agent; SPY index shifts from 7 to 6 | [Row comparison](02-data_integrity.txt) |

### Split details

TSLA was already in the watchlist and absent from original lots. Used the brief’s TSLA August 2022 3-for-1 split case, with purchase date **2022-01-03**, quantity **7**, cost **$123.45**. Initial typing left an unsaved draft until focus moved to the empty draft cost field; the first `entered` capture must not be treated as a saved lot. The subsequent saved and reopened captures show the exact values. Stock detail shows **7 股 · 均价 $123.45**, total cost **$864.15**, and the correct date. Cover P&L also exposes quantity, average cost, and date. No watchlist entry was added. [Entry record](02-split_lot_entered.txt), [saved](02-split-inner-saved.txt), [reopened](02-split-inner-reopened.txt), [detail](02-split-inner-detail.txt), [cover P&L](02-refresh-cover-pnl-before.txt).

### Refresh observations

- Inner positions: captures at **19:44:02, 19:44:41, 19:45:21, 19:46:24**. Draft quantity `29` and first accessible IBKR row bounds `[801,279][1848,406]` persisted; activity stayed MainActivity and UI stayed positions. Captured quotes did not demonstrate multiple refreshes. File names containing `refresh1/2` are observation labels, not proof of refresh. [Detailed observations](02-refresh-observations.txt).
- Cover positions: **19:49:31 → 19:50:32** retained draft `29` and first accessible AMD row. At **19:50:40**, the erroneous tap deleted AMD; at **19:51:35** SPY became the first accessible row. This invalidates the cover scroll check. Draft was cleared afterward. [Before](02-refresh-cover-positions-before.txt), [observation](02-refresh-cover-positions-observation1.txt), [after](02-refresh-cover-positions-after.txt), [cleared](02-refresh-cover-positions-cleared.txt), [incident](02-incident.txt).
- Inner P&L update labels advanced **19:47:03 → 19:47:33 → 19:48:19**. Order remained AAPL, AMD, AMZN, IBKR, META, NVDA, SPY, TSLA. NVDA prices were **124.98 → 125.00 → 125.02**; TSLA **345.68 → 345.85 → 346.07**. Blank taps did not navigate. [Values and bounds](02-refresh-observations.txt), [input/activity evidence](02-input_checks.txt).
- Cover P&L captures **19:52:18 → 19:52:57 → 19:53:37** showed changed prices, including SPY **702.36 → 702.92 → 702.76** and TSLA **346.00 → 346.05 → 345.94**. Visible order remained NVDA, AAPL, SPY, AMZN, META, TSLA, with identical row bounds. Header update time was offscreen; capture times and price changes provide the evidence. AMD was already missing. [Values and bounds](02-refresh-observations.txt).

### Sort sequence

Inner price ascending at **19:48:31**: IBKR 76.82, NVDA 125.02, AMZN 249.25, AAPL 340.95, TSLA 346.07, AMD 405.30, META 641.03, SPY 702.57. Second tap at **19:48:38** reversed price order (NVDA had refreshed to 124.99). Third at **19:48:42** restored market-value descending: IBKR 1,410,415.20; NVDA 799,937.92; AMD 283,710.00; AAPL 238,665.00; SPY 175,642.30; AMZN 49,850.00; META 32,051.50; TSLA 2,422.49. The same inner UI includes contemporaneous watchlist quotes, but a complete independent cross-check for every ticker was not performed. [Full sort values](02-sort-observations.txt), [tap 1](02-sort-inner-tap1.txt), [tap 2](02-sort-inner-tap2.txt), [tap 3](02-sort-inner-tap3.txt).

Cover asc: IBKR, NVDA, AMZN, AAPL, TSLA, META, SPY. Desc: SPY, META, TSLA, AAPL, AMZN, NVDA, IBKR. Third tap: IBKR, NVDA, AAPL, SPY, AMZN, META, TSLA by descending value. Top/bottom captures are sequential, so live values can differ between captures. These observations exclude accidentally deleted AMD. Exact values and timestamps are in [sort observations](02-sort-observations.txt); separate quotes were captured afterward, not simultaneously: [quote reference](02-cover-quotes-sort-reference.txt).

## Baseline versus final

All dates below are **2026-12-08**. Values are USD cost per share. Baseline source: [full positions](02-before_positions.txt), [screenshot/UI](02-before-inner-positions.txt). Final source: [positions](02-after_positions.txt), [screenshot/UI](02-cleanup-inner-positions.txt), [comparison](02-data_integrity.txt).

| Baseline row | Symbol | Cost | Quantity | Final |
|---:|---|---:|---:|---|
| 1 | IBKR | 12.89 | 18360 | Identical, row 1 |
| 2 | NVDA | 5.29 | 6400 | Identical, row 2 |
| 3 | AAPL | 113.57 | 700 | Identical, row 3 |
| 4 | META | 215.15 | 50 | Identical, row 4 |
| 5 | AMZN | 49.76 | 200 | Identical, row 5 |
| 6 | AMD | 36.38 | 700 | **MISSING; not restored** |
| 7 | SPY | 253.20 | 250 | Values/date identical, now row 6 |

Watchlist remained exactly **QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD, GOOG, AAPL, AMZN, META, VOO, ANT**. AMD remains in the watchlist; its lot is missing. [Before](02-before_watchlist_order.txt), [after](02-after_watchlist_order.txt), [comparison](02-data_integrity.txt).

## Cleanup and remaining work

TSLA test lot removed; draft cleared; no test watchlist entry needed removal. Final P&L shows default **持仓市值，降序排列**. Widget interval still **15 分钟**. Settings restored and read back: timeout **30000**, plugged-in setting **2**, rotation **0**, override **Optional.empty**. Final APK hash matches. [Final positions](02-cleanup-inner-positions.txt), [P&L](02-final-inner-pnl-default.txt), [widget](02-final-widget-settings.txt), [settings](02-final_settings.txt), [hash](02-final_apk_sha.txt).

**Remaining:** with user permission, restore AMD 700 @ 36.38 dated 2026-12-08 between AMZN and SPY, then repeat final integrity capture. No app bug is asserted from the accidental deletion. The run cannot be considered successful. [Incident and pending permission](02-incident.txt), [failed integrity](02-data_integrity.txt).

## Selected screenshots

Each image has a same-stem `.txt` UI dump. Only Market Viewer content is featured.

![Original seven lots](02-before-inner-positions.jpg)
![TSLA reopened on inner](02-split-inner-reopened.jpg)
![TSLA detail](02-split-inner-detail.jpg)
![TSLA on cover before incident](02-split-cover-reopened-bottom.jpg)
![Inner default sort](02-sort-inner-tap3.jpg)
![Cover before the erroneous tap; AMD delete control at upper right](02-refresh-cover-positions-observation1.jpg)
![Final six original lots — AMD missing](02-cleanup-inner-positions.jpg)
