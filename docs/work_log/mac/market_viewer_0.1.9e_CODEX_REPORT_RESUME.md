# Round 9f combined report — paused

Tool/model: Codex gpt-6-astra, driving adb directly; no agy CLI on the Mac.

## First attempt
The 09:55–10:01 EST attempt stopped on a clock-layout UI and black capture despite unlocked flags. Under the clarified rule, that evidence does not establish a PIN lock. No installation or data edits were made. Settings were restored. The original [report](market_viewer_0.1.9e_CODEX_REPORT.md) is preserved unchanged.

## Resume: December 10, 2026
Start 10:05:37 EST, pause 10:06:35 EST ([start](01-resume-start-time.txt), [pause](01-pause-time.txt)). Device present ([devices](01-resume-adb-devices.txt)), Awake with an ON display ([power](01-resume-power.txt)), keyguard showing=false and deviceLocked=0 ([keyguard](01-resume-keyguard.txt)). Physical/base state OPENED (3), override empty ([state](01-resume-device-state.txt)). No wake or unlock action needed.

Market Viewer was visible on the inner display, showing 10:05 ET and 盘中: regular-session UI ([image](01-resume-active.jpg), [dump](01-resume-active.txt)). Visible holdings differed from the brief: IBKR 18,360 shares, NVDA 6,400, AMD 700. Visible watchlist prefix: QQQ, IBKR, NVDA, SPCX, TSLA, BTC-USD, AMD, GOOG. Full order and lot costs/dates were not yet verified. No holdings were edited.

Opened 更多 ([menu](01-before-menu.txt)); the next tap targeted its observed 编辑持仓 coordinates. The subsequent dump showed another app, so input stopped. Concurrent phone use is suspected, not proven. The intended positions filenames contain unrelated foreground content, NOT positions evidence ([dump](01-before-inner-positions.txt)). Its image is not featured for privacy. No further input to that app was attempted.

## APK
Mac target matches 13,123,962 bytes and SHA-256 6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8 ([verification](01-apk-mac-sha.txt)). No install performed: required baseline incomplete. Existing package reports versionCode 10, versionName 0.1.9 ([package](01-before-package.txt)). Final read-only pull saved as 01-final-installed-base.apk; its SHA-256 is recorded in [final hash](01-final-apk-sha.txt), with [installed path](01-installed-path.txt). This is the existing APK, not an installed copy of the target.

## Results
| Item | Cover | Inner | Status | Reason / evidence |
|---|---|---|---|---|
| 1: historical split lot | Not run | Not run | PARTIAL | Baseline interrupted before install or lot entry; [foreground dump](01-before-inner-positions.txt) |
| 1: subsequent split after saving | Not run | Not run | NOT TESTABLE | Requires a future split event; data-source changes prohibited; debug options not inspected |
| 2: refresh jump | Not run | Not run | PARTIAL | No timed page observations or confirmed refresh sequence |
| 3: P&L sorting | Not run | Not run | PARTIAL | No P&L sorting or quote comparison |

No split lot entered; no entered/observed split values, refresh times, or sort sequences available. No PASS or Market Viewer defect established.

## Cleanup and integrity
No install, lot edit/deletion, draft entry, watchlist reorder, widget change, or sort change intentionally performed. Full baseline versus final equality cannot be established. Reducing IBKR to the expected 16,744 or deleting AMD would alter pre-existing data and was not done. Widget interval and default P&L sort remain unverified.

Original settings captured ([before](01-before-settings.txt)); stay-awake temporarily enabled. Restored settings read back 30000 / 2 / 0 and override empty ([final](01-final-settings.txt)). No throwaway lots were created.

## Screenshots and pending work
Only one meaningful resume test image: [unlocked Market Viewer](01-resume-active.jpg), with adjacent PNG and UI dump. The first attempt's [black image](00-before-inner-list.jpg) documents the prior stop. Four to eight meaningful verification images cannot be supplied before testing resumes. First-attempt files preserved.

Awaiting confirmation that the phone can remain idle in Market Viewer and that actual pre-existing holdings should be preserved despite the expected-data mismatch. Installation and all three test items remain pending.
