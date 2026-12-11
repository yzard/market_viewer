Implement round 8d/8e for market_viewer (repo /home/zyin/dev/market_viewer). Implementer: Codex gpt-6.2-astra. LOCAL ONLY: do not push, do not add remotes, do not change version (stay 0.1.9, versionCode 10). Do not kill the pre-existing interactive agy pid 215925. Make sure every emulator/container/process you start exits.

Base: 56b6088.

Design specs from agy (read fully, follow them; if something is infeasible, choose the closest robust option and document why):
- docs/design/round8d-2x2-row-cap.md
- docs/design/round8e-chart-swipe-news-alarms.md (if present)

FIRST commit: commit the agy design docs/mockups for this round as their own commit.

Requirements (from Zhuo via 幕僚长, 2:17 and 2:22 AM ET Dec 10):
A. 2x2 row cap: Zhuo's real Z Fold 8 2x2 shows 7 rows on both inner and cover screens; should be 5. Cap the 2x2 (Small) at AT MOST 5 ticker rows at every size (cover, inner, reference, portrait, landscape). Tall cells: spread extra height across the 5 rows (taller rows, possibly somewhat bigger fonts scaled with row height, clamped, nothing clipped) or even padding; rows whole and corner-safe; no big empty band at the bottom. Cells fitting fewer than 5 whole rows unchanged (132x140 cover = 4). Handle launcher-reported size differing from actual (orientation-correct / conservative choice); document approach. Keep all round 8c behavior: no footer on 2x2/2x4, session icon left of extended price, right-aligned session column, sparkline at every size, full-precision prices.
   Add Fold-tall test cases: 2x2 168x260, 196x300, 220x360, plus tall cover cases (e.g. 132x200, 152x240). Assert exactly 5 whole rows and that rows fill the height evenly.
   Add a debug-only logcat tag (e.g. MVWidgetSize) logging received OPTION_APPWIDGET_MIN/MAX_WIDTH/HEIGHT, OPTION_APPWIDGET_SIZES, provider, orientation. Report the tag.
   2x4 and 4x4: do not change row counts; measure and report rows shown at tall sizes (2x4 ~344x260, 4x4 ~344x520).
B. Detail chart prior-day paging: a horizontal swipe/fling on the chart must page through trading days (‹ › pager already works); long press or press-and-hold drag must still scrub the crosshair. Instrumented tests: fling paging; scrub still works.
C. News: restore a reachable entry, collapsed by default (e.g. collapsed "News" section at bottom of detail and/or menu item). Must not auto-open. Article tap opens default browser via existing openNews ACTION_VIEW fix. Add a test. Report exactly where the entry is.
D. Exact alarms: reduce lateness of 1/5-minute widget refresh without USE_EXACT_ALARM (e.g. setWindow with small window, expedited WorkManager fallback). When user picked 1-minute widget refresh and exact alarms not permitted, show a Settings hint linking to ACTION_REQUEST_SCHEDULE_EXACT_ALARM. If exact allowed, use exact. Report measured/expected lateness.

Tests: matrix reference, cover, inner, Fold-tall; dark/light; zh/en; overnight/pre/post/regular. Idle frames 0. ./build_android.sh verify, assemble-debug, instrumented-test green, lint 0 errors. Rebuild dist/android/debug/market-viewer-0.1.9-debug.apk.

Shots to ~/market_viewer_notes/v0.1.9-widgets3/shots/ (and copy into repo docs/screenshots/v0.1.9-widgets3/ if that's the convention), with MANIFEST.md; each PNG < 300 KB:
- 2x2 before (56b6088) and after at Fold-tall sizes (168x260, 196x300, 220x360, tall cover), overnight en-dark and zh-light, plus pre and post; after must show exactly 5 rows.
- 2x2 after at reference and cover (132x140), to show no regression; include 2x4 and 4x4 tall sizes if useful.
- Swipe paging: before and after a fling on the detail chart showing the date change.
- News entry collapsed and expanded.
- Settings exact-alarm hint.
Commit implementation, then evidence. Final message: tip + commits, APK size + sha256, test counts, lint, idle, approach + fonts at tall sizes, 2x4/4x4 findings, logcat tag, news entry location, alarm approach + lateness, shot list, git status -sb, processes.

Supervisor notes:
- round8d proposes "defensive above-max tall anchors" SizeF entries in the RemoteViews size map. Implement only if correct: verify against AOSP RemoteViews.getRemoteViewsToApply selection rules (choose the largest key fitting within the actual size) and explain the result; if anchors could be chosen wrongly, prefer the normalized orientation pair. Document what was done.
- round8e alarm: declaring SCHEDULE_EXACT_ALARM is fine; do NOT add USE_EXACT_ALARM. The expected lateness numbers in round8e are design estimates; report what you could actually measure on the emulator (e.g. adb shell dumpsys alarm) and label estimates as estimates.
- News: keep the list dock-free and the cold-restore guard. Two entries are designed (collapsed detail section; overflow menu Business News) — implement both as designed unless infeasible; report exact locations.
