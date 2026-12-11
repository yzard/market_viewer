# Codex brief: deploy task (NO TESTING) — install market_viewer APK 0be19f5 on Z Fold 8

This is an install-only task. adb = /opt/homebrew/bin/adb -s RFGL80ME0WA.
Output folder (new): ~/dev/market_viewer_verify_work/deploy_0be19f5/  (create it; do not overwrite anything in other folders).

## STRICT RULES
- NO UI operations at all: no `input tap`, `input swipe`, `input text`, `input keyevent`, no `monkey`, no `am start`, no launching/navigating anything, never enter or bypass a PIN, no screenshots, no uiautomator dump.
- Do not change any holdings, watchlist or app data. Do not send ANY input events.
- Do not change screen settings (no stayon, no timeout, no rotation, no device_state).
- Do not modify the market_viewer repo on Arch (only read/copy the APK). Do not push, publish, or contact anyone. Never use Claude Code.
- If anything is unexpected, or a stop condition below is hit, STOP and report; do not work around it.

## Steps
0. Create ~/dev/market_viewer_verify_work/deploy_0be19f5/.
   Copy the APK from the Arch box with scp (read-only on Arch):
   `scp desk:dev/market_viewer/dist/android/debug/market-viewer-0.1.9-debug.apk ~/dev/market_viewer_verify_work/deploy_0be19f5/market-viewer-0.1.9-0be19f5-debug.apk`
   Also record the Arch source size and SHA-256 with a read-only remote command:
   `ssh desk "stat -c %s ~/dev/market_viewer/dist/android/debug/market-viewer-0.1.9-debug.apk; sha256sum ~/dev/market_viewer/dist/android/debug/market-viewer-0.1.9-debug.apk; git -C ~/dev/market_viewer log -1 --format='%h %s'"`
   Save to deploy_0be19f5/arch_source.txt. Record Mac copy size (stat -f %z) and SHA-256 (shasum -a 256) in deploy_0be19f5/mac_copy.txt.
   Expected: 13,137,494 bytes, SHA-256 79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890. If Arch source or Mac copy differs, STOP (do not install) and report.
   If scp/ssh fails, STOP and report.
1. `adb devices -l`: RFGL80ME0WA must be listed as `device`. If missing or `unauthorized`, STOP and report.
2. Read-only check of phone state: `dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'`, `dumpsys power | grep mWakefulness=`, `dumpsys window | grep isKeyguardShowing`, `dumpsys trust | grep -m1 deviceLocked`. Record with ET timestamp to deploy_0be19f5/preflight.txt (use `TZ=America/New_York date`).
   - If the phone is locked (keyguard showing / deviceLocked=1) and would need a PIN, STOP and report.
   - If the foreground is a DIFFERENT app than Market Viewer (e.g. WeChat, Douyin, Grok, or launcher while he is interacting) or the phone appears to be actively in use by Zhuo, STOP and report without installing.
   - If the foreground is Market Viewer (info.zhuoyin.marketviewer), or the screen is off/asleep with the phone idle and unlocked, proceed. If in doubt, stop and report.
3. Re-verify the Mac copy size and SHA-256 right before installing; if either differs from expected, STOP.
4. Record installed version before: `dumpsys package info.zhuoyin.marketviewer | grep -iE 'versionCode|versionName|lastUpdateTime'` > deploy_0be19f5/version_before.txt.
5. Record ET start time to deploy_0be19f5/install_started.txt, run `/opt/homebrew/bin/adb -s RFGL80ME0WA install -r ~/dev/market_viewer_verify_work/deploy_0be19f5/market-viewer-0.1.9-0be19f5-debug.apk`, save full output + exit status to deploy_0be19f5/install_output.txt, record ET end time to deploy_0be19f5/install_finished.txt. If install fails, STOP and report.
6. `pm path info.zhuoyin.marketviewer`, pull base.apk to deploy_0be19f5/installed-base.apk, record size and sha256 in deploy_0be19f5/installed_hash.txt.
7. `dumpsys package info.zhuoyin.marketviewer | grep -iE 'versionCode|versionName|lastUpdateTime'` > deploy_0be19f5/version_after.txt.
8. Re-check phone state read-only (same commands as step 2, with ET timestamp) > deploy_0be19f5/state_after.txt. Do not change the foreground.
9. Write deploy_0be19f5/DEPLOY_REPORT.md with all results (three sizes + three SHA-256 values, install result and ET times, versions, phone state before/after), and confirm explicitly that no UI input was sent.
