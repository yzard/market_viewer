# Codex brief: CONTINUE deploy of market_viewer 0be19f5 to Z Fold 8 (INSTALL ONLY, NO TESTING)

Zhuo says the Z Fold 8 is reconnected (01:24 ET). The previous attempt stopped at 01:23 ET because adb listed no devices. Continue now.

Output folder: ~/dev/market_viewer_verify_work/deploy_0be19f5/ ALREADY EXISTS and contains files from earlier attempts
(DEPLOY_BRIEF.md, RESUME_NOTE.md, DEPLOY_REPORT.md, codex_run*.log, last_message*.txt, devices.txt, arch_source.txt,
mac_copy.txt, stopped_at.txt, the APK). Its existence is EXPECTED and is NOT a reason to stop. Use it.
Do NOT overwrite or delete any existing file there. Write all new output files with the prefix `run3_`
(e.g. run3_devices.txt, run3_DEPLOY_REPORT.md).

adb = /opt/homebrew/bin/adb -s RFGL80ME0WA. All timestamps with `TZ=America/New_York date`.

## STRICT RULES
- NO UI operations at all: no `input tap/swipe/text/keyevent`, no `monkey`, no `am start`, no launching or navigating
  anything, never enter or bypass a PIN, no screenshots, no uiautomator dump, no waking/unlocking the phone.
- Do not change holdings, watchlist or app data. Do not change any phone settings (no stayon, timeout, rotation, device_state).
- Do not modify the market_viewer repo on Arch (read-only ssh/scp only). Do not push, publish, or contact anyone. Never use Claude Code.
- If anything unexpected happens or a stop condition is hit, STOP and report; do not work around it.

## Steps
1. `/opt/homebrew/bin/adb devices -l` > run3_devices.txt. RFGL80ME0WA must be listed as `device`.
   If missing, `unauthorized`, or `offline`, STOP and report (record ET time in run3_stopped_at.txt).
2. Re-check hashes (expected 13,137,494 bytes, SHA-256 79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890):
   - Mac copy: `stat -f %z` and `shasum -a 256` of
     ~/dev/market_viewer_verify_work/deploy_0be19f5/market-viewer-0.1.9-0be19f5-debug.apk > run3_mac_copy.txt
   - Arch source (read-only):
     `ssh desk "stat -c %s ~/dev/market_viewer/dist/android/debug/market-viewer-0.1.9-debug.apk; sha256sum ~/dev/market_viewer/dist/android/debug/market-viewer-0.1.9-debug.apk; git -C ~/dev/market_viewer log -1 --format='%h %s'"` > run3_arch_source.txt
   If either differs from expected, DO NOT INSTALL, STOP and report. Do not re-copy unless the Mac copy is missing.
3. Phone state before, read-only via dumpsys only, with ET timestamp > run3_preflight.txt:
   `dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'`, `dumpsys power | grep mWakefulness=`,
   `dumpsys window | grep -iE 'isKeyguardShowing|mDreamingLockscreen'`, `dumpsys trust | grep -m1 deviceLocked`.
   - If the phone is locked (keyguard showing / deviceLocked=true) — stop, do not install, report (never try to unlock).
     Exception: if the screen is off/asleep AND deviceLocked=false (no secure lock), proceed.
   - If the foreground is some other app that suggests Zhuo is actively using the phone (e.g. WeChat, Douyin, Grok), STOP and report.
     Market Viewer or the launcher in the foreground while unlocked is fine; proceed.
4. `dumpsys package info.zhuoyin.marketviewer | grep -iE 'versionCode|versionName|lastUpdateTime'` > run3_version_before.txt
5. Record ET start > run3_install_started.txt, run
   `/opt/homebrew/bin/adb -s RFGL80ME0WA install -r ~/dev/market_viewer_verify_work/deploy_0be19f5/market-viewer-0.1.9-0be19f5-debug.apk`
   save full output + exit status > run3_install_output.txt, ET end > run3_install_finished.txt.
   If install fails, STOP and report.
6. `pm path info.zhuoyin.marketviewer` > run3_package_path.txt; pull base.apk to run3_installed-base.apk;
   record its size and SHA-256 > run3_installed_hash.txt.
7. version after > run3_version_after.txt (same command as step 4).
8. Phone state after (same dumpsys commands as step 3, ET timestamp) > run3_state_after.txt. Do not change the foreground.
9. Write run3_DEPLOY_REPORT.md: install result + ET start/end, the three sizes and three SHA-256 values
   (Arch source, Mac copy, pulled base.apk), Arch HEAD, versions before/after, phone state before/after,
   and explicitly confirm that no UI input was sent.
