# Codex brief: deploy task (NO TESTING) — install market_viewer APK on Z Fold 8

This is an install-only task. adb = /opt/homebrew/bin/adb -s RFGL80ME0WA.

## STRICT RULES
- NO UI operations at all: no `input tap`, `input swipe`, `input text`, `input keyevent`, no `monkey`, no `am start`, no launching/navigating anything, never enter a PIN, no `uiautomator dump` needed.
- Do not change any holdings, watchlist or app data. Last round a test agent deleted Zhuo's AMD lot by mistake, so do not send ANY input events.
- Do not change screen settings (no stayon, no timeout, no rotation, no device_state).
- Do not push, publish, or contact anyone. Never use Claude Code.
- Do not take screenshots of other apps or send any screenshot anywhere. You do not need screenshots.

## Steps
1. `adb devices -l`: RFGL80ME0WA must be listed as `device`. If missing or `unauthorized`, STOP and report.
2. Read-only check whether Zhuo is actively using the phone: `dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'`, `dumpsys power | grep mWakefulness=`, `dumpsys window | grep isKeyguardShowing`, `dumpsys trust | grep -m1 deviceLocked`. Record to ~/dev/market_viewer_verify_work/deploy_a9cb935/preflight.txt.
   - At 20:49 ET the foreground was info.zhuoyin.marketviewer (Market Viewer itself), awake, unlocked.
   - If the foreground is a DIFFERENT app (e.g. WeChat, Douyin, Grok, launcher while he is interacting) or the phone appears to be actively in use by him, STOP and report without installing. If the foreground is Market Viewer, or the screen is off/asleep with the phone idle, proceed (adb install does not need the screen). If locked, installing is still possible but do not unlock; proceed only if the device is unlocked OR screen-off idle — if in doubt, stop and report.
3. APK: ~/dev/market_viewer_verify_work/market-viewer-0.1.9-a9cb935-debug.apk must be 13,133,695 bytes and SHA-256 f809cd2fcb9c7da3aa286ca9247a6d17523300bf69368fdefcb5171877f71875. Verify with stat and shasum; if either differs, STOP.
4. Record installed version before: `dumpsys package info.zhuoyin.marketviewer | grep -iE 'version|lastUpdateTime'`.
5. `adb install -r ~/dev/market_viewer_verify_work/market-viewer-0.1.9-a9cb935-debug.apk`. Save the full output to deploy_a9cb935/install_output.txt.
6. `pm path info.zhuoyin.marketviewer`, pull base.apk to deploy_a9cb935/installed-base.apk, report size and sha256 (must equal 13,133,695 / f809cd2f...f71875).
7. `dumpsys package info.zhuoyin.marketviewer | grep -iE 'versionCode|versionName|lastUpdateTime'`.
8. Re-check foreground app read-only (dumpsys window). 
9. Write ~/dev/market_viewer_verify_work/deploy_a9cb935/DEPLOY_REPORT.md with all results, times in America/New_York, and confirm explicitly that no UI input was sent.
