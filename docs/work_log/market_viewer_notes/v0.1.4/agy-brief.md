You are the DESIGNER for /home/zyin/dev/market_viewer (iOS Stocks language; docs/design/ including sessions.md, widgets.md, detail.md, round3-conformance.md, tokens.*). Prefer your installed skills. DESIGN ONLY in docs/design/: no Kotlin/XML, no build, no commit, no push.

Device feedback on v0.1.3 (Fold 8, English UI except list header date). Decide exact English strings and placements, then re-render the affected HTML+PNG mockups (headless Chrome).

1. Unambiguous trade date vs wall-clock time.
   Current list header: "☾ Overnight · Mon Dec 7 · 10:48 PM EST" — looks like Monday 10:48 PM but it's Sunday evening. Make both unambiguous everywhere (list header, detail session line / trade-date line, widget headers and bottom bars that show time).
   Prefer something like: "☾ Overnight · Mon Dec 7 trading day · Sun 10:48 PM EST".
   Provide a compact and a compact-widget form when space is tight (2x2/2x4).
   Apply the same pattern to Pre-Market, After Hours, At close, Paused, Market closed, Holiday. Examples:
   - After Hours Fri 7:59 PM with Fri regular close: "After Hours · Fri Dec 4 trading day · Fri 7:59 PM EST"
   - Pause Mon 8:30 PM: "Paused · Mon Dec 7 trading day starts 9:00 PM tonight"
   - Holiday MLK Mon Jan 18 2 PM: already "Holiday · Tue Jan 19 trading day starts 9:00 PM tonight"
   Add a tight string matrix (session × compact/full) to sessions.md and a Round 3c section of round3-conformance.md.

2. Locale: every date and time in the app and widgets must use a consistent English (en-US) locale, never the system locale. The Fold in zh-CN showed the large list date as "十二月 6" while the rest of the app was English. Specify typography of the large list date stays as designed (large gray month+day) but always English: "December 6". Widget "Dec 7", "Fri Dec 4", "Sun 10:48 PM EST" likewise. Document this as a hard rule in tokens/sessions.

3. Unify the regular-close label across widget sizes. Today: 4x4 "Close: Fri Dec 4", 2x4 "Fri close", 2x2 "Close · Dec 4". Prefer "Close · Fri Dec 4" wherever it fits. If 2x2 is too narrow, give the shortest form that still includes the weekday+month+day or an explicit documented truncation ("Close · Fri 4" is not acceptable; "Close · Dec 4" only if Friday is already implied by context — otherwise keep "Fri Dec 4"). Update widgets.md and re-render widget-2x2, 2x4, 4x4 overnight dark (and light if easy).

Also re-render list-overnight-dark (and light if you have one) with the new header string, and detail-overnight-dark/light if the detail header changes.

Print the chosen string matrix and file list, then exit.
