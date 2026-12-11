# market_viewer v0.1.4 — on-device test, Galaxy Z Fold 8 (SM-F971U1), serial RFGL80ME0WA
Run: Mon Dec 7 2026, ~12:06–12:32 AM ET (US 23/5 overnight still live)

## APK
- Copied via `desk` from Arch `/home/zyin/dev/market_viewer/dist/android/debug/market-viewer-0.1.4-debug.apk` (tip 68c8e28)
- 12,056,321 bytes, sha256 `9abcb3519f46a2d33a7fb45419a8e6aa7638c51bfc6132f169c190adfc64e652` (match)
- Installed with `adb install -r --user 0` over 0.1.3 while still locked; versionName 0.1.4 / versionCode 5
- Pulled `base.apk` from `pm path` → same sha256

## Unlock
- Locked at start; light poll every ~2 min; unlocked at 00:06:40 ET (America/New_York). Never entered PIN.

## Pass/fail

| Item | Result | Notes / evidence |
|---|---|---|
| List/detail header "Mon Dec 7 trading day · Sun/Mon HH:MM PM EST" | PASS | Wall clock was Mon after midnight: "Mon Dec 7 trading day · Mon 12:07 AM EST". Shots 01, 03 |
| Large date English on zh-CN phone | PASS | "December 7". Shot 01 |
| All three widgets "Close · Fri Dec 4" | PASS | Cover/inner widgets. Shots 11, 12, 13, 20 |
| 52W High/Low immediate on cold start | PASS | NVDA detail ~1.5s after open: 243.37 / 124.50 (no "—"). Shot 02 |
| Timed refresh 1 min | PASS | Set 00:11:31; app header 12:11→12:12→12:14; AlarmManager deliveries ~every 1 min (device rtc 13:11–13:13 = ET 00:11–00:13) |
| Timed refresh 5 min | PASS (widget) | Set 00:25:42; widget 12:19→12:30 (~5–11 min from last/manual); ELAPSED_WAKEUP alarm scheduled. Foreground header kept ticking ~1/min while app visible (separate from widget alarm) |
| Manual only | PASS | Selected (blue ✓); no marketviewer Alarm{} while Manual; widget stayed "Mon 12:19 AM" for ≥90s with no auto change. Shots 15 |
| Widget ⟳ tap | PASS | 12:18 AM → 12:19 AM after tap. Shots 12→13 |
| Follow System + system theme switch | PASS | `cmd uimode night yes/no`; app list followed. Shots 06–09 |
| Cover settings each theme | PASS | Light / Dark / Follow System. Shots 04b, 05, 06, 07 |
| Cover widgets | PARTIAL | Pin dialog works on cover; widgets land on home pages with `appWidgetDisplayId=0` (main/inner grid). One UI Cover Screen Widgets list empty (`coverWidgetList=""`); no separate cover-only host found. Extra 2×2 + 4×4 pinned. Shot 11 |
| Software fold/unfold | PASS | `device_state state 3` then `0`, then `reset`. App relaid out CLOSED↔OPENED. Physical fold not possible (phone stayed physically closed). Shots 17–19 |
| 15-min gap observation (≥45 min / 3 cycles) | SKIPPED | Per steering (0.1.5 incoming). Partial 1-min/5-min/manual data above only |
| Widget row spacing | SKIPPED | Per steering — Arch implementing in 0.1.5 |

## Overnight still live during run
- Chart caption through ~12:06 AM, header current, OVERNIGHT shading; Nasdaq overnight still open until 3:55 AM ET. No overnight→pre handoff captured (ended ~12:32 AM ET).

## Observed refresh gaps (partial)
- **1 min:** alarm deliveries approx every 60s while 1-min selected (rtc 13:11:26, 13:12:28, 13:12:58, 13:13:28 device = ET 00:11–00:13). App header advanced minute-by-minute in foreground.
- **5 min:** one widget bump 12:19→12:30 after enabling 5-min at 00:25:42; alarm present.
- **Manual:** no auto bump for ≥90s; no Alarm{} while Manual.
- **Widget ⟳:** immediate (12:18→12:19).

## Issues
No blocking bugs. Spacing not filed (0.1.5). Cover-only widget host not available on this One UI build without enabling Cover Screen Widgets separately — note only.

## One UI quirks
- Same as 0.1.3: dual-display screencap IDs; pin dialog Chinese; widgets go to last home-page pair; `pm` needs `--user 0`.
- Cover Screen Widgets feature appears unused (`coverWidgetList` empty), so pins go to main home grid even when requested from cover.

## Permissions
None newly granted.

## Final phone state
- screen_off_timeout=30000, stay_on_while_plugged_in=2 (restored)
- system night mode: yes (restored)
- device_state override: empty / CLOSED
- App: Theme Follow System, Invert off, refresh interval 15 minutes (default)
- Test widgets left in place (5 instances: Large×2, Medium×1, Small×2)
- eBay/Amazon folder untouched; market_viewer 0.1.4 remains installed

---

# Addendum — Round 4, physical unfold (Mon Dec 7 2026, ~1:03–1:07 AM ET)

Still on installed 0.1.4 (versionCode 5); nothing new was installed. Overnight still live.

## Physical unfold
- PASS. `mBaseState=OPENED` (identifier 3), `mCommittedState=OPENED`, `mOverrideState=empty` — real hinge, not a software override. Unlocked. Inner display 0 (`4630947004648141459`) active, 2448×1848 @ 420dpi.

## Layout baseline (0.1.4 is still single-pane)
| Shot | Result |
|---|---|
| Unfolded landscape watchlist | PASS. Centered column with large side margins (~437 px). No clipping/overflow. `fold-physical-inner-land-list` |
| Unfolded landscape NVDA detail | PASS after load; see issues. `fold-physical-inner-land-NVDA`, `-waited`, `-scrolled` |
| Unfolded portrait watchlist | PASS. More rows visible (through AMZN). No overflow. `fold-physical-inner-port-list` |
| Unfolded portrait NVDA detail | PASS. Chart, caption, full stats, and footer all fit without scroll. `fold-physical-inner-port-NVDA` |

No two-pane sidebar (expected; that is 0.1.5). No unusable targets. Clickable hit boxes were not undersized.

## Clipping / overflow
- Portrait: no overflow vs 1848×2448; no issues.
- Landscape list: no overflow vs 2448×1848.
- Landscape detail: KEY STATISTICS and the first stats row are clipped by the bottom inset until you scroll. After a fling, Open–Exchange and the Yahoo/BOATS footer are fully visible and usable. Not a blocker.
- Landscape chart first paint: at ~4 s after opening NVDA the plot was a blank grey rectangle (accessibility already reported 245 points). After ~10 s the overnight line, session bands, axes, and caption painted correctly. Repro: open a 1D detail in inner landscape and screenshot immediately. Shots: `fold-physical-inner-land-NVDA` (blank) vs `fold-physical-inner-land-NVDA-waited` (painted).

## State across rotation / fold
- Landscape → portrait: NVDA detail was kept (same ticker, quote, range 1D).
- Physical fold-back: not possible — hinge stayed OPENED the whole time; did not wait.

## Cover widgets
Not re-inspected; One UI `coverWidgetList` was already empty in the earlier 0.1.4 run.

## Final phone state
- screen_off_timeout=30000, stay_on_while_plugged_in=2
- system night mode: yes (unchanged)
- wm user-rotation restored to `lock 0` (original); accelerometer_rotation stayed 0
- no device_state override; phone left physically OPENED
- App: Follow System, Invert off, 15-minute default (confirmed in `fold-physical-final-settings`)
- Test widgets left in place; eBay/Amazon folder untouched
