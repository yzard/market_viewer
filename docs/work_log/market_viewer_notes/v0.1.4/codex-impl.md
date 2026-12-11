You are the implementer for /home/zyin/dev/market_viewer (local git main, tip 07aaa90, v0.1.3 -> bump to 0.1.4; NEVER push/add remote; never print secrets). Prefer installed skills (general-coding, project-structure, add-modify-codebase, code-formatting, naming-conventions, docker-build). Build via ./build_android.sh (Docker, Pixel 6 API 35, America/New_York).

Inputs:
- Design (agy, already in the working tree): docs/design/sessions.md (Round 3c string matrix), round3-conformance.md, widgets.md, detail.md, tokens; mockups/png list-overnight-*, widget-*-overnight-*, detail-overnight-*. Implement exact strings.
- Refresh investigation: /home/zyin/market_viewer_notes/v0.1.4/refresh-findings.md

Work, in this order:

A. BEFORE shots of v0.1.3 (current APK dist/android/debug/market-viewer-0.1.3-debug.apk, do not rebuild it). On the API 35 emulator, capture to /home/zyin/market_viewer_notes/v0.1.4/before/:
  - list-header-dark.png (list with current ambiguous "☾ Overnight · Mon Dec 7 · … PM EST")
  - list-zh-CN-dark.png (set device locale to zh-CN, show the large list date "十二月 …" bug)
  - widget-2x2-close-dark.png, widget-2x4-close-dark.png, widget-4x4-close-dark.png (showing the three different close labels)
  Use the existing screenshot / pin harness if possible; set locale via adb (persist.sys.locale=zh-CN && reboot or app-language) then restore en-US. Manifest the method and ET times.

B. Implement 0.1.4:
1. Unambiguous trade-date vs wall-clock strings everywhere (list header, detail, widgets that show time) per agy's matrix. Example: "☾ Overnight · Mon Dec 7 trading day · Sun 10:48 PM EST".
2. Format EVERY date and time in the app and widgets with Locale.US (en-US), never the system locale. The large list date must be "December 6" even when the device is zh-CN. Add JVM tests that temporarily set Locale.CHINA / zh-CN and assert English month names and "Mon Dec 7" / "Sun 10:48 PM" / "December 6". Add an instrumented test that sets the app/device locale to zh-CN and asserts the large list date and session header contain English month/weekday tokens, not 十二月 / 周一.
3. Unify widget close labels to agy's choice, defaulting to "Close · Fri Dec 4" on 2x2, 2x4 and 4x4 wherever it fits.
4. 52W High/Low: on first open of detail they currently show "—" for ~10 s. Show them immediately from the v7 quote fields (fiftyTwoWeekHigh/Low or equivalent) or last cache; if those fields are missing, use a skeleton/placeholder (shimmer or faint reserved space) rather than a long-lived dash. Add a unit test that a quote-only snapshot (no chart yet) already supplies 52W values to the stats panel, and an instrumented test that the first frame of detail (or a frame before chart history returns) is not a bare "—" when the quote has 52W.
5. Widget refresh bug (see refresh-findings.md): at the 15-minute setting, QuoteWorker currently applies a second full-interval freshness guard (`now >= snapshot.attempted + 900_000`). A worker that starts 1 second before due SKIPS the fetch, reports success, and WorkManager schedules the next run ~15 minutes later — almost 30 minutes between fetches, even on an awake connected phone. This can explain a widget stuck at 10:52 PM past 11:03 PM (the next due would have been ~11:07 if the last full refresh was 10:52; OR a skip could push it to ~11:22).
   Fix: a valid periodic widget invocation must perform its scheduled fetch without that second full-interval freshness test. Keep mutex, current-setting and widget-presence checks, and overnight chart reuse. Give the periodic path its own trigger. Keep the due calculation for the in-app foreground timer and the 1/5-minute short alarms. Tradeoff: an occasional fetch shortly after a manual refresh is OK.
   Add a regression test: manual refresh, then a periodic invocation at 14 minutes 59 seconds, must fetch (and may still reuse overnight charts).
   Update docs/refresh.md with the confirmed period (900_000 ms), flex (also 900_000 ms / full period in WorkManager 2.10.0 when omitted), ExistingPeriodicWorkPolicy.UPDATE, network constraint, expected timing, and the WORST-CASE delay:
     - Prompt dispatch after a successful periodic run: next eligibility ~15 min after worker completion, plus fetch/redraw; Android gives no hard maximum.
     - The v0.1.3 skip bug could produce nearly 30 min between fetches; this is fixed in 0.1.4.
     - Doze can still defer work across multiple intervals.
     - A first pin shows cache immediately; new work is eligible immediately; existing work keeps its schedule.
   Copy refresh-findings.md into docs/round3c-refresh-findings.md.

C. AFTER shots of 0.1.4 to /home/zyin/market_viewer_notes/v0.1.4/after/ with the same five names (list-header-dark, list-zh-CN-dark, widget-2x2/2x4/4x4-close-dark) plus compare/ side-by-sides (before | after, and agy mockup | after where mockups exist). Write /home/zyin/market_viewer_notes/v0.1.4/MANIFEST.md. Restore emulator locale to en-US.

D. ./build_android.sh verify, assemble-debug, instrumented-test — all must pass. Commit logically (include agy design files). Shut emulator/containers; no leftover processes.

Final report: commit SHAs, JVM/lint/instrumented counts, APK path/size/sha256, refresh findings + documented worst-case delay, shot paths, anything not done.
