You are the designer for market_viewer v0.1.8 (Android, tip db9f02a / 0.1.7). Repo /home/zyin/dev/market_viewer. Read docs/design/* (especially sessions.md, language.md, refresh-v016.md, design-spec.md), docs/market-schedule.md, docs/refresh.md, and the Kotlin sources noted below. Docs only under docs/design/** (and update docs/market-schedule.md / docs/refresh.md if the handoff/redraw rules belong there). Prefer installed skills. No Kotlin edits, no git push/remotes; leave uncommitted. Write ~/market_viewer_notes/v0.1.8/agy-summary.md when done. Create docs/design/round7-v018.md as the master spec for this round.

Physical Galaxy Z Fold 8 testing of 0.1.6/0.1.7 found six issues. Decide exact UX/copy (en + 简体中文) and rules. Mockups only where they help (handoff states, Chinese timezone header); PNG < 300 KB, both themes if you render.

1. IDLE REDRAW / BATTERY (most important — Codex will fix; you decide UX)
Observed: ~50 fps continuous painting and 35–55% CPU on Fold while idle with unchanged quotes; blocks screen-reading automation. 0.1.5 did not do this.
Likely code clues (confirm by reading):
- `StockList.kt` `LiveStatus`: `rememberInfiniteTransition` pulsing the live dot every 1200 ms forever while session is active — this forces continuous Compose invalidation/redraw even when quotes are unchanged.
- `ChartSkeleton.kt` infinite shimmer (should only run while loading).
- `StockList.kt` loading bar infinite transition.
- `SessionDisplay.displayClock()` already ticks once per minute — that is fine; do NOT make it per-second.
Decide: replace the continuous Live pulse with a static green/fresh dot (or a single one-shot pulse only when a successful tick lands, then hold). Spec the idle-redraw rule: when a tick is a no-op / quotes unchanged and no transient loading UI is showing, the UI must not recompose or redraw continuously (no infinite animations on the steady-state list/detail). Mention acceptable one-shot feedback.

2. OVERNIGHT → PRE-MARKET HANDOFF (seen live 3:58–4:00 AM ET on 0.1.6)
NVDA flipped every refresh between last overnight print (137.02 @ 3:54) and “暂无夜盘成交”; overnight lines on every watchlist row appeared/disappeared (list jumped). At 4:00:03 “盘前 等待报价”; real pre print at 4:00:36.
Schedule facts (docs/market-schedule.md): Nasdaq overnight ends 3:55 AM; Arca continues to 4:00 AM; pre-market starts 4:00 AM. Code already keeps Overnight label until pre (`MarketSchedule.kt` comment). The flicker is from quote/print acceptance and UI binding (`Quote.activePrint` requires print.session == schedule.session).
Decide exact states and bilingual copy for:
- Nasdaq listing after 3:55 before 4:00 (handoff window): hold last valid overnight print (recommended) OR a single waiting state — pick one and justify. Must not flicker missing overnight.
- Arca listing 3:55–4:00: overnight can still trade until 4:00 — keep showing last/current overnight print.
- At/after 4:00 until first pre-market print: one stable waiting-for-pre-market state (copy for list row subtitle, detail hero/session line, widgets 2x2/2x4/4x4). Do not alternate with overnight-missing.
- Once a pre-market print arrives: show pre as today.
- Rule for stale overnight prints during handoff (accept last overnight print even if schedule.session has moved, until pre print or waiting state takes over). Idempotent; no list jump.
Mockups optional: list-handoff-nasdaq-dark, detail-waiting-pre-dark (zh and/or en).

3. CHINESE TIMEZONE LABEL
Detail/list header shows “GMT-05:00” in Chinese. English correctly shows EST (or EDT). Decide: use 美东时间 for America/New_York in zh (or 美东夏令时间 / 美东标准时间 if you want EST vs EDT distinction — recommend one clear rule covering both offsets). Exact replacement for every user-visible zone string that currently uses pattern `z` under zh-CN. Chart axis already uses “美东” in one place — make headers consistent. Cover EST (−05:00) and EDT (−04:00).

4. EDIT WATCHLIST POLLING (implementation-heavy; brief note)
Foreground poll stops because `MainActivity` sets `watching = !edit && …`. Spec: keep in-app realtime polling while Edit Watchlist is open (edit is an overlay on Stocks, not a leave of the foreground market screen). Do not show “行情延迟·重试中” merely because edit was open. LiveStatus may stay visible under/near edit or be unchanged — say so.

5. COPY: “day” vs “trading day”
English list header and 2x4 footer say “Mon Dec 7 day”; 4x4 says “trading day”. Standardize on “trading day”. Check Chinese for the same inconsistency (e.g. “日” vs “交易日”) and unify. Give exact en + zh strings for list header, widget footers (2x2/2x4/4x4), and any schedule captions that used the short form.

6. POSITION FORM KEYBOARD IN LANDSCAPE
Save is covered by the keyboard. Spec: keep Save reachable — prefer scroll-into-view / imePadding on the dialog and bottom sheet (body already has verticalScroll+imePadding; the Dialog/ModalBottomSheet host may need ime/windowInsets and a sticky Save or ensure Save is inside the scroll). Exact guidance for Dialog (two-pane/landscape) and ModalBottomSheet (phone).

Update language.md string keys as needed. Update sessions.md / market-schedule.md with the handoff state machine. Index in README.md.
