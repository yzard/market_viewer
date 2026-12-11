# Market Viewer deployment report

Result: SUCCESS. Install-only deployment to Z Fold 8, serial RFGL80ME0WA.
All times in this report are America/New_York (EST). Device package timestamps were converted from the confirmed device timezone, Asia/Shanghai.

- Device check: RFGL80ME0WA listed as `device`, model SM_F971U1.
- Preflight: 2026-12-10 20:49:34 EST.
- Foreground before install: info.zhuoyin.marketviewer/.MainActivity. Additional null focus entries were present.
- Power: Awake (mWakefulness=1). Keyguard showing: false. deviceLocked=0.
- Preflight decision: proceed; Market Viewer foreground and device unlocked.
- Source APK: market-viewer-0.1.9-a9cb935-debug.apk.
- Source size (stat): 13,133,695 bytes, matches requirement.
- Source SHA-256 (shasum): f809cd2fcb9c7da3aa286ca9247a6d17523300bf69368fdefcb5171877f71875, matches requirement.
- Before installation: versionCode=10, versionName=0.1.9; lastUpdateTime=2026-12-10 19:41:10 EST.
- Install started: 2026-12-10 20:49:58 EST.
- Install finished: 2026-12-10 20:50:05 EST.
- Command: `/opt/homebrew/bin/adb -s RFGL80ME0WA install -r /Users/zyin/dev/market_viewer_verify_work/market-viewer-0.1.9-a9cb935-debug.apk`.
- Install exit status: 0.

Full install output:

```text
Performing Streamed Install
Success
```

Installed package path:

```text
package:/data/app/~~F9HCaJogg6A6vifhaqe-8w==/info.zhuoyin.marketviewer-8EK618n9V5WV-lOB3JjDqw==/base.apk
```

- Pulled base APK: deploy_a9cb935/installed-base.apk.
- Installed APK size: 13,133,695 bytes, matches requirement.
- Installed APK SHA-256: f809cd2fcb9c7da3aa286ca9247a6d17523300bf69368fdefcb5171877f71875, matches source and requirement.
- After installation: versionCode=10, versionName=0.1.9; lastUpdateTime=2026-12-10 20:50:05 EST.
- Verification finished: 2026-12-10 20:50:25 EST.
- Foreground after installation: com.sec.android.app.launcher/com.sec.android.app.launcher.activities.LauncherActivity; mFocusedApp=null. No action was taken to change the foreground.

No UI input was sent. No app was launched or navigated, no PIN entered, no tests run, no screenshots taken, and no screen settings changed. No commands were issued to modify holdings, watchlists, or app data; the update used `install -r` to preserve existing data. Nothing was pushed or published and nobody was contacted. the designer was not used.

Raw evidence: preflight.txt, version_before.txt, install_output.txt, package_path.txt, version_after.txt, foreground_after.txt, and timestamp files in this directory. Raw package evidence retains the device's original timezone.
