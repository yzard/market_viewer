# market_viewer 0.1.9 (tip 1467bcd) — Round 9f on-device test: NOT COMPLETED (blocked)

Device: Samsung Z Fold 8, adb RFGL80ME0WA, on Zhuo's MacBook Pro. Date: 2026-12-10. All times America/New_York (ET).

## Outcome
Round 9f did **not** get as far as the baseline-before-install, the install, or test items 1–3. The build was **not installed**. There were two attempts, both run by Codex CLI on the Mac, and both stopped early:
1. **Attempt 1, 09:55:46–10:01:29 ET.** The device was present and unlocked (isKeyguardShowing=false, deviceLocked=0). At 09:55 the inner screen showed WeChat with the keyboard open. After Market Viewer was launched, the UI dump showed a clock/date/battery/weather layout and the inner screencap was black, while the keyguard flags still said unlocked. Codex stopped conservatively, calling it "locked". No PIN was entered.
2. **Attempt 2 (resume, with a clarified lock rule), 10:05:37–10:06:35 ET.** The phone was awake, the display ON and unlocked, and Market Viewer was visible on the inner screen. Codex opened 更多 (the menu showed 盈亏 / 编辑自选股 / 编辑持仓 / 财经新闻 / 设置). Before the tap on 编辑持仓, the foreground switched to **Douyin (抖音)**, a short-video app, so Codex stopped device input because of suspected concurrent phone use. It also saw that the holdings differ from the brief (see below) and asked for confirmation.

## Hash checks
| Check | Size | SHA-256 | Result |
|---|---|---|---|
| Arch source `~/dev/market_viewer/dist/android/debug/market-viewer-0.1.9-debug.apk` | 13,123,962 B | 6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8 | matches expected |
| Mac copy `~/dev/market_viewer_verify_work/market-viewer-0.1.9f-debug.apk` | 13,123,962 B | 6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8 | matches expected (aapt: vc10, 0.1.9) |
| Phone installed base.apk (read-only pull, 10:06 ET) | 13,119,373 B | 0c62126d0cf24e392a900848ad1b82879f9034841888bda73b79e87055fe5904 | **the 9e build, not 9f**. 9f was never installed. lastUpdateTime 2026-12-10 19:46:30 phone time = 06:46 ET |

## Driving tool/model
Codex CLI `/opt/homebrew/bin/codex exec -m gpt-6-astra` drove the phone in both attempts. **agy:** there is still no `agy` CLI on the Mac. Antigravity.app's Resources/bin only has language_server and webm_encoder. So Codex was the fallback. This bot ran no adb/UI steps itself.
Briefs: `~/dev/market_viewer_verify_work/codex9f/BRIEF.md` and `BRIEF_RESUME.md`.

## Test items
| Item | Cover | Inner | Status | Reason |
|---|---|---|---|---|
| 1 Splits: new lot dated before a past split | – | – | NOT RUN | Blocked before baseline/install. The separate claim about auto-adjusting an already-saved lot after a later split would be NOT TESTABLE anyway: a split after saving can't be simulated on the device, and changing data sources isn't allowed. |
| 2 Refresh jump | – | – | NOT RUN | Blocked |
| 3 P&L sort | – | – | NOT RUN | Blocked |

## Data: expected vs what the device shows now (IMPORTANT)
- Brief expectation: positions IBKR 16744 @ $11.58 and NVDA 6400 @ $5.29. Watchlist QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD, GOOG, AAPL, AMZN, META, VOO, ANT.
- End of round 9e (07:01 ET, `0.1.9d_shots/90-inner-final-positions.txt`): 编辑持仓 had IBKR 16744 @ 11.58 (2026/12/08) and NVDA 6400 @ 5.29 (2026/12/08). The list showed 16744股 and 6400股.
- 9f resume, 10:05 ET, inner list (`01-resume-active.txt/.jpg`):
  - IBKR row: **18360股 · $1,455,581**, +$1,218,920 (+515.05%)
  - NVDA row: 6400股 · $831,936, +$798,080 (+2357.28%)
  - AMD row: **700股 · $305,001**, +$279,535 (+1097.68%)
  - NVDA detail "我的持仓": 6400 股 · 均价 $5.29 · 成本 $33,856.00 · 2026年12月8日 购入
  - Visible watchlist prefix: QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD, GOOG (the rest is below the fold; full order not captured).
- So **Zhuo's holdings changed between the end of 9e (07:01 ET) and 10:05 ET**: IBKR went from 16744 to 18360 shares, and there is a new AMD 700-share position. Neither Codex attempt edited, added or deleted any lot (both run records say so). The change was made outside these runs, most likely by Zhuo on the phone. The 编辑持仓 page was not captured, so lot-level cost/date for IBKR and AMD are not verified.
- Neither attempt installed anything or changed data. There is no pre-install baseline for 9f.

## Settings / cleanup
- No throwaway lots were created, so there was nothing to delete.
- Settings readback after both attempts (`final_settings.txt`, `01-final-settings.txt`): screen_off_timeout 30000, stay_on_while_plugged_in 2, accelerometer_rotation 0, mOverrideState Optional.empty. Device OPENED (inner). Original values before the run were the same.
- Widget refresh interval was not inspected in 9f (it was 15 分钟 at the end of 9e).

## What's needed to resume
1. Zhuo confirms the phone can stay idle, with no one using it, during the test (both stops followed other apps coming to the foreground: WeChat, then Douyin).
2. Zhuo confirms the current holdings (IBKR 18360, NVDA 6400, AMD 700) are his intended data and should be preserved as the baseline. The brief's "IBKR 16744, no AMD" should not be treated as the target to restore.

## Files
- Mac shots: `~/dev/market_viewer_verify_0.1.9e_shots/`
- Box: `/workspace/market_viewer_verify_019e/`
