# the designer — v0.1.9 design pass for the non-P&L items (2026-12-09)

Repo `/home/zyin/dev/market_viewer` @ `f2eecf9`. Docs only, all uncommitted. No push, no remote changes, no Kotlin edits. I did this pass alone because agy/gemini was unavailable (OAuth timeout).

## Files

Main spec: `docs/design/round8-v019.md`, rewritten.
- New sections: decision table, mockup index, N1, N2/N3, items 1–9, strings (§10), conformance checks C1–C13 (§11), open questions (§12).
- The P&L section is kept. Its P1 now uses the label `Edit Positions`.

Updated:
- `docs/design/widgets.md`: v0.1.9 note plus new §3.6 (side-by-side rows, sizes, L0–L4 fit ladder, supersessions).
- `docs/design/language.md`:
  - New §4.10 with the v0.1.9 strings and the narrow-header zone rule.
  - `menu_refresh_now` and `list_offline_age` marked retired.
  - `news_footer_hint` changed.
- `docs/design/two-pane.md`: §5.4 says News is hidden; new §5.5 covers Positions, P&L and the header.
- `docs/design/pnl.md`: §2.1 menu row 3 is now `Edit Positions` / `编辑持仓`.
- `docs/design/README.md`: round8 entry, a v0.1.9 Round 8 mockup table (15 rows), handoff item 12.
- `docs/refresh.md`:
  - New sections on launch refresh and the stale banner, and on screen-on widget refresh with battery/Doze notes.
  - News is no longer fetched; the overlay polling note is updated.
- `docs/data-sources.md`: prior-trading-day chart endpoint, News marked not requested, `openNews` note.

Mockups: 15 HTML files with @2x PNGs. All PNGs are 77–209 KB, under the 300 KB limit.
- `widget-{2x2,2x4,4x4}-sidebyside-overnight-{dark,light}`
- `two-pane-header-{en,zh}-dark`
- `position-{edit,add}-landscape-ime-dark`
- `list-no-news-dark`, `list-offline-banner-stale-dark`
- `detail-prior-day-dark`
- `menu-overflow-dark`, `edit-all-positions-dark`

Mockup caveat: in `two-pane-header-zh-dark`, an orange annotation label slightly overlaps the detail-pane hero price. It is cosmetic.

## Key decisions

### Dec 7 nits
- **N1 — timezone in the narrow sidebar header.**
  - Cause: every sidebar tier is under 360 dp, so the header uses `listStatus(compact = true)`, whose `EEE h:mm a` pattern has no zone.
  - Fix: the status wraps to two lines, and line 2 is always the wall clock with its zone: `Sun 10:48 PM EST`/`EDT` or `周日 22:48 美东时间`.
  - Line 2 is 11 sp, one line, never ellipsized. At 264 dp and 1.3× font scale it needs at most about 130 dp and has 162 dp.
  - New helper: `listStatusLines()`.
- **N2/N3 — landscape position form.**
  - Remove moves out of the scrolling fields into the sticky footer as `[Remove][Save Position]`.
  - The footer stays pinned even when the form scrolls.
  - Bounds rule for both buttons: `bottom ≤ imeTop − 8dp` and `top ≥ safeTop + header`.
  - `PositionFormImeTest` covers add/edit × three landscape devices × which field is focused. New test tags: `positionSave`, `positionRemove`.

### Dec 9 items
1. **Widget rows.**
   - Each row is one line: symbol, session quote, sparkline, price block.
   - Fonts grow 1–1.5 sp. Row minimums stay 32/37 dp, so row counts don't change on any device.
   - One fit ladder per widget, from L0 (`☾ 668.42 −0.14%` with sparkline) to L4 (stacked, only on the 132 dp cover).
     - The session % is dropped first, then the sparkline, then the glyph.
   - Expected results:

     | Widget | Ladder level |
     |---|---|
     | 2×2 reference | L2 |
     | Fold cover 2×2 | L4 |
     | 2×4 / 4×4 reference | L0 |
     | Fold cover 5×6, 2×4 / 4×4 | L1 |

   - Session words leave the rows; the caption bar still names the session.
   - **4×4 keeps the company name, always on line 2.**
2. **Screen-on widget refresh.**
   - A receiver for `ACTION_SCREEN_ON` and `ACTION_USER_PRESENT` is registered at runtime in `Application.onCreate`.
   - On each broadcast it redraws widgets from cache right away. It then starts a debounced (60 s) expedited `QuoteWorker`, only when a market is active or the cache is stale.
   - This is documented as best effort. Android 14+ defers `ACTION_SCREEN_ON` while the app is cached, and a dead process has no receiver.
   - Periodic WorkManager and alarms remain the guarantee. No foreground service.
3. **Business News hidden.** The dock and every trigger are deleted. A restored `page == "News"` is forced back to the list. No news requests.
4. **Refresh on open.**
   - Every `ON_START` runs a full refresh right away (10 s debounce) and resets the poller.
   - "Fresh" means the newest successful quote is less than 2 h old (`STALE_AFTER_MS = 7_200_000`).
   - The yellow banner shows only when data isn't fresh and an attempt this foreground has finished. Per-row failures never trigger it.
5. **1D chart paging.**
   - A `HorizontalPager` holds today plus 5 prior trading days; swiping right goes back.
   - Each prior page covers `21:00 D−1 → 20:00 D` from Yahoo 5m bars. Yahoo has no overnight bars for past days, so that band is labelled "No overnight data" instead of being filled in.
   - `% = (currentPrice − close_D) / close_D`.
     - `currentPrice` is the live header mark: the accepted extended-hours print, otherwise `quote.price`. This is the same price as positions §4.1.
     - `close_D` is the split-adjusted daily close for that day, from the cached 1M history.
   - Page indicator: `‹ Fri Dec 4 trading day ›` plus 6 dots. Long-press scrubs; a swipe changes page.
6. **Refresh Now** is removed from the menu. TalkBack users get a `Refresh` accessibility action on the list header instead.
7. **Edit Positions page.**
   - A held section, including held tickers that are not in the watchlist (`+ Watch` re-adds them).
   - A section for watchlist tickers without a position (`+ Add`).
   - Rows open the existing editor.
   - Removing a ticker from the watchlist never deletes its position. `forList()` now also keeps quotes for held symbols, so a re-add restores P&L at once. Snackbar: `Removed X · position kept`.
8. **Menu order:** `P&L · Edit Watchlist · Edit Positions · Settings`. This is consistent with pnl.md P1.
9. **News crash.**
   - `openNews(url)` accepts only http/https links (via `webLink`) and opens them with `ACTION_VIEW` + `CATEGORY_BROWSABLE` from the unwrapped Activity, or with `NEW_TASK` when there is none.
   - It catches `ActivityNotFoundException`, `SecurityException` and `AndroidRuntimeException`.
   - Custom Tabs and the `androidx.browser` dependency are removed.
   - Suspected cause: the fallback ran on the localized non-Activity context, and only `ActivityNotFoundException` was caught. I had no stack trace, so this is a hypothesis.

## Open questions for Zhuo
1. On the 132 dp Fold cover 2×2, symbol and session quote can't share one line at the larger fonts, so it falls back to the stacked layout (L4). Is that OK?
2. Should 4×4 keep the company name (current decision), or drop it to gain about one row on the cover screen?
3. Is 5 prior trading days enough for chart paging? Yahoo serves 5m bars for about 60 days.
4. Should screen-on refresh also run when the widget interval is `Manual only`? Currently yes, with the 60 s debounce.

## Sources (screen-on research, read 2026-12-09)
- https://developer.android.com/about/versions/14/behavior-changes-all
- https://developer.android.com/guide/components/broadcasts
