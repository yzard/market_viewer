# Round 9f device test — locked

Run stopped before baseline completion and installation because the UI dump showed lock-screen clock/widgets. No PIN was entered or bypass attempted. System lock flags conflict with the UI evidence, so this is a conservative lock-screen stop, not a confirmed PIN lock.

Tool/model note requested by brief: Codex gpt-6-astra (agy CLI unavailable). Exact runtime model and agy availability were not independently verified. Device operations used adb directly.

## Start and stop

- Device RFGL80ME0WA was present as `device`: [00-adb-devices.txt](00-adb-devices.txt).
- Initially unlocked: window reported `isKeyguardShowing=false`, trust reported `deviceLocked=0`; active inner screenshot showed an open app. Evidence: [window](00-keyguard-window.txt), [trust](00-keyguard-trust.txt), [initial screenshot](00-before-active.jpg). The initial screenshot contains unrelated personal content and is not reproduced here.
- Physical state OPENED (3), no override: [00-device-state.txt](00-device-state.txt).
- Recorded start: December 10, 2026, 09:55:46 EST; stop: 10:01:29 EST. This falls within normal US regular-session hours; live app quotes were not verified. Evidence: [start](00-start-time.txt), [stop](00-stop-time.txt).
- After an app launch attempt, the baseline dump contained the date, large clock, battery/weather widgets and notification count instead of Market Viewer: [00-before-inner-list.txt](00-before-inner-list.txt). The associated [screenshot](00-before-inner-list.jpg) is black. Its filename reflects the intended capture, not actual list content. Stop-time flags still report unlocked: [window](00-stop-keyguard-window.txt), [trust](00-stop-keyguard-trust.txt).

## APK verification

Mac APK matches both expected values: 13,123,962 bytes; SHA-256 `6e5b580568a1746cb2746d3e33382a0aa6942e5d34d587d7796c82fefbf070d8`. Evidence: [apk_mac_sha.txt](apk_mac_sha.txt).

Installation was not attempted. Target APK versionCode/versionName were not independently extracted. Existing package details were recorded in [before_package.txt](before_package.txt). Installed/final APK pulls were not performed after the stop.

## Results

| Item | Cover | Inner | Status | Reason | Evidence |
|---|---|---|---|---|---|
| 1: historical split lot | Not run | Not run | NOT TESTABLE | Lock-screen stop before lot entry | [UI dump](00-before-inner-list.txt) |
| 1: split after saved lot | Not run | Not run | NOT TESTABLE | Requires a subsequent split event; no data-source changes allowed; debug options not inspected | [Run record](run_actions.txt) |
| 2: refresh jump | Not run | Not run | NOT TESTABLE | No page refresh observations or typing performed | [Run record](run_actions.txt) |
| 3: P&L sorting | Not run | Not run | NOT TESTABLE | No sorting performed | [Run record](run_actions.txt) |

No split symbol, cost, quantity or date was entered. No refresh times or sort sequences were observed. No PASS is claimed.

## Data and cleanup

Baseline watchlist and positions were not obtained; final equality therefore cannot be verified. No lots or drafts were created, edited or deleted. Widget interval and P&L sort were not inspected or changed. See [run_actions.txt](run_actions.txt).

Original settings: screen timeout 30000, plugged-in stay-awake 2, rotation 0, no device-state override: [before_settings.txt](before_settings.txt). Stay-awake was temporarily enabled. Cleanup executed the requested timeout/stay-awake/rotation restoration and device-state reset. Readback confirms 30000 / 2 / 0 and `mOverrideState=Optional.empty`: [final_settings.txt](final_settings.txt).

## Bugs and screenshots

No Market Viewer bugs established; testing was blocked before the app baseline. Only two screenshot pairs exist because of the early stop: [initial inner display](00-before-active.jpg) and [black baseline-attempt capture](00-before-inner-list.jpg). Four to eight meaningful test screenshots could not be produced. Each PNG has a corresponding JPEG. The default-display screencap initially failed; an explicit inner-display capture succeeded.
