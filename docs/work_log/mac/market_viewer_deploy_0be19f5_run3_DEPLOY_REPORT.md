# Run 3 deployment report

Installed market_viewer 0be19f5 on Z Fold 8 (RFGL80ME0WA) successfully using adb install -r. Exit status: 0.

- ET start: Fri Dec 11 01:27:07 EST 2026
- ET end: Fri Dec 11 01:27:12 EST 2026
- Arch HEAD: 0be19f5 Add round 8l news-sheet verification evidence

| Artifact | Bytes | SHA-256 |
| --- | ---: | --- |
| Arch source | 13137494 | 79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890 |
| Mac copy | 13137494 | 79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890 |
| Pulled installed base.apk | 13137494 | 79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890 |

All three sizes and hashes match the expected artifact.

## Version before

```text
versionCode=10 minSdk=26 targetSdk=35
    versionName=0.1.9
    lastUpdateTime=2026-12-11 09:50:05
```

## Version after

```text
versionCode=10 minSdk=26 targetSdk=35
    versionName=0.1.9
    lastUpdateTime=2026-12-11 14:27:12
```

Package lastUpdateTime values above are verbatim device output; deployment timestamps are ET.

## Phone state before

```text
Fri Dec 11 01:26:45 EST 2026
  mCurrentFocus=null
  mFocusedApp=null
  mCurrentFocus=Window{69efc9c u0 NotificationShade}
  mFocusedApp=ActivityRecord{40869634 u0 com.sec.android.app.launcher/.activities.LauncherActivity t2686}
  mWakefulness=Dozing
mWakefulness=3
    mShowingDream=false mDreamingLockscreen=false
    isKeyguardShowing=false
    mShowingDream=false mDreamingLockscreen=false
    isKeyguardShowing=false
 User "Zhuo Yin" (id=0, flags=0x4c13) (current): trustState=UNTRUSTED, trustManaged=0, deviceLocked=0, isActiveUnlockRunning=0, strongAuthRequired=0x0
```

The phone was dozing with deviceLocked=0 and isKeyguardShowing=false. This satisfies the brief's asleep/no-secure-lock exception. The focused app was the launcher, with NotificationShade as the current focus.

## Phone state after

```text
Fri Dec 11 01:27:42 EST 2026
  mCurrentFocus=null
  mFocusedApp=null
  mCurrentFocus=Window{69efc9c u0 NotificationShade}
  mFocusedApp=ActivityRecord{40869634 u0 com.sec.android.app.launcher/.activities.LauncherActivity t2686}
  mWakefulness=Dozing
mWakefulness=3
    mShowingDream=false mDreamingLockscreen=false
    isKeyguardShowing=false
    mShowingDream=false mDreamingLockscreen=false
    isKeyguardShowing=false
 User "Zhuo Yin" (id=0, flags=0x4c13) (current): trustState=UNTRUSTED, trustManaged=0, deviceLocked=0, isActiveUnlockRunning=0, strongAuthRequired=0x0
```

The observed foreground and lock/wake state remained unchanged.

## Scope confirmation

No UI input was sent. No app was launched, no testing was performed, and no screenshots or UI dumps were taken. No wake/unlock operation or phone settings change was performed. No holdings, watchlist, or app-data editing/clearing was performed. Arch access was read-only. No push, publication, or contact with others occurred. Existing output files were preserved; all new files use the run3_ prefix.
