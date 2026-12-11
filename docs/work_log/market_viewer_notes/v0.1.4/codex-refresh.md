READ-ONLY investigation in /home/zyin/dev/market_viewer (tip 07aaa90, v0.1.3). Do NOT edit app code or commit; never push; never print secrets. Prefer installed skills.

Device report: on the 15-minute default, a Fold 8 widget time stayed at 10:52 PM until at least 11:03 PM (11+ minutes late, possibly still waiting). Confirm the WorkManager period, flex, constraints, unique work name, existing-work policy, and how overnight/open vs pause/closed scheduling works (docs/refresh.md and the Kotlin workers / AlarmManager / chained OneTimeWork). Determine:
- exact period and flex for the 15-minute setting
- whether flex, Doze, or "existing work not replaced" could delay the first run past 15 min
- what the documented / actual worst-case delay is after a widget is pinned or after the last successful update, during an OPEN overnight session (no Doze if the device is charging/interactive; also the Doze worst case)
- whether 1- and 5-minute paths are used at the 15-minute setting by mistake, or 15-min WorkManager is correctly selected
- any bug (period set to 15 min but first run scheduled far later, flex window starting late, timezone, trade-date window, "not due yet" logic using last-fetch + 15m incorrectly)

Write /home/zyin/market_viewer_notes/v0.1.4/refresh-findings.md with file:line citations, the expected worst-case delay to put in docs/refresh.md, and a recommended code fix if the 11+ minute stall is a bug rather than documented WorkManager flex. No leftover emulators/containers. Print a concise summary and exit.
