# Codex brief: Round 9f RESUME (market_viewer 0.1.9 tip 1467bcd, Galaxy Z Fold 8)

First read the original brief: /Users/zyin/dev/market_viewer_verify_work/codex9f/BRIEF.md . ALL of its HARD RULES, test items, cleanup and report requirements still apply. This file only adds clarifications after the first attempt (09:55–10:01 ET).

## What happened in the first attempt
- The device was present and unlocked at 09:55 ET (isKeyguardShowing=false, deviceLocked=0). At that moment the inner screen showed WeChat with the keyboard open (Zhuo may have been using the phone himself).
- After `monkey` launched Market Viewer, the UI dump showed a clock/date/battery/weather page and the inner screencap was black. Flags still said isKeyguardShowing=false, deviceLocked=0. The run stopped conservatively as "locked".
- No install or data edits were made. Settings were restored to 30000 / 2 / 0, override empty.

## Clarification of the lock rule
- A black inner screencap is NOT by itself a lock screen. It can mean the screen is off / dozing (timeout). An unlocked phone whose screen went off may show the lock-screen clock layout (or Always-On Display) when it wakes, but if the keyguard is not showing / not secure it is not PIN-locked.
- Diagnose before deciding, and save the evidence:
  1. `adb devices -l`. If RFGL80ME0WA is not `device`, stop and report "no device".
  2. Power: `dumpsys power | grep -E 'mWakefulness=|Display Power: state=|mScreenOn'` and `dumpsys display | grep -E 'mScreenState|mGlobalDisplayState'`.
  3. Keyguard: `dumpsys window | grep -iE 'isKeyguardShowing|mDreamingLockscreen|isKeyguardSecure'`, `dumpsys window policy | grep -iE 'keyguard|showing'`, `dumpsys trust | grep -E 'deviceLocked'`.
- If the screen is off/dozing and the device is NOT locked (deviceLocked=0), you may wake it with `adb shell input keyevent KEYCODE_WAKEUP` (only WAKEUP, never POWER, which toggles). Re-take the screencap and UI dump of the active display.
- If a lock screen is visible after waking (clock/date layout with a swipe/unlock hint, or any PIN/password/pattern pad), STOP and report "locked". NEVER enter or bypass a PIN, and do NOT swipe to dismiss a lock screen.
- Exception only: if the screen is off/dozing (wakefulness Asleep/Dozing) AND the keyguard is not showing and deviceLocked=0, WAKEUP is allowed as above. If after WAKEUP the app content is visible and no lock screen, continue.
- Do not type into, send anything in, or otherwise interact with other apps (e.g. WeChat). Launching Market Viewer is fine.
- Keep the screen awake again: record original settings, then `svc power stayon true`.

## Then continue the original brief from STEP 1
Baseline BEFORE install (P&L page, 编辑持仓 positions page, watchlist order; screenshots + UI dumps + values), verify Mac APK size/sha256, `adb install -r`, pull installed base.apk and hash it, then items 1–3 on cover and inner, cleanup, restore settings, final APK hash.

## Output
Same shots folder: /Users/zyin/dev/market_viewer_verify_0.1.9e_shots/ . Do not overwrite the first-attempt files; name new files with prefix `01-` for resume start (e.g. 01-resume-power.txt, 01-resume-active.jpg). Write the combined report to /Users/zyin/dev/market_viewer_verify_0.1.9e_shots/CODEX_REPORT_RESUME.md (keep CODEX_REPORT.md as the first-attempt record). State which tool/model drove the device (Codex gpt-6-astra; no agy CLI on the Mac).
